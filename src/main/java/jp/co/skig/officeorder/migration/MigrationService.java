package jp.co.skig.officeorder.migration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import jp.co.skig.officeorder.migration.csv.MigrationCsvReader;
import jp.co.skig.officeorder.migration.jdbc.Db2BatchWriter;
import jp.co.skig.officeorder.migration.logging.MigrationLogger;
import jp.co.skig.officeorder.migration.verify.MigrationVerificationService;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Orchestrates the existing CSV, Db2 writer, verification, and logging
 * components.
 */
@Service
public class MigrationService {

    private static final Pattern ORDER_BY = Pattern.compile(
            "(?is)\\bORDER\\s+BY\\s+(.+?)\\s*;");

    private final MigrationCsvReader csvReader;
    private final Db2BatchWriter db2BatchWriter;
    private final MigrationVerificationService verificationService;
    private final MigrationLogger migrationLogger;
    private final DataSource dataSource;
    private final TransactionTemplate transactionTemplate;
    private final Path csvDirectory;
    private final Path exportTableDirectory;
    private final int batchSize;

    @Autowired
    public MigrationService(MigrationCsvReader csvReader,
            Db2BatchWriter db2BatchWriter,
            MigrationLogger migrationLogger,
            DataSource dataSource,
            PlatformTransactionManager transactionManager,
            @Value("${app.migration.csv-dir:sql/db2/migration/data}") String csvDirectory,
            @Value("${app.migration.export-table-dir:sql/db2/migration/export/tables}") String exportTableDirectory,
            @Value("${app.migration.service-batch-size:200}") int batchSize,
            @Value("${app.migration.target-schema:DB2INST1}") String targetSchema) {
        this(csvReader, db2BatchWriter, migrationLogger,
                new MigrationVerificationService(targetSchema),
                dataSource, transactionManager, csvDirectory,
                exportTableDirectory, batchSize);
    }

    MigrationService(MigrationCsvReader csvReader,
            Db2BatchWriter db2BatchWriter,
            MigrationLogger migrationLogger,
            MigrationVerificationService verificationService,
            DataSource dataSource,
            PlatformTransactionManager transactionManager,
            String csvDirectory,
            String exportTableDirectory,
            int batchSize) {
        if (csvReader == null || db2BatchWriter == null || migrationLogger == null
                || verificationService == null || dataSource == null || transactionManager == null) {
            throw new IllegalArgumentException("Migration dependencies are required");
        }
        if (batchSize < 1) {
            throw new IllegalArgumentException("Migration batch size must be at least one");
        }
        this.csvReader = csvReader;
        this.db2BatchWriter = db2BatchWriter;
        this.migrationLogger = migrationLogger;
        this.verificationService = verificationService;
        this.dataSource = dataSource;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.csvDirectory = Path.of(csvDirectory);
        this.exportTableDirectory = Path.of(exportTableDirectory);
        this.batchSize = batchSize;
    }

    /** Runs all tables in the existing Db2BatchWriter registration order. */
    public MigrationResult migrate() {
        boolean migrationStarted = false;
        boolean migrationEndAttempted = false;

        try {
            migrationLogger.logMigrationStart();
            migrationStarted = true;

            db2BatchWriter.resetCounts();

            List<String> tables = db2BatchWriter.tableRegistrationOrder();
            List<TableResult> tableResults = new ArrayList<>(tables.size());

            long verificationSuccess = 0;
            long verificationFailure = 0;
            boolean overallSuccess = true;

            for (String table : tables) {
                try {
                    TableResult result = migrateTable(table);
                    tableResults.add(result);
                    if (result.verificationSuccess()) {
                        verificationSuccess++;
                    } else {
                        verificationFailure++;
                        overallSuccess = false;
                    }
                } catch (Exception ex) {
                    overallSuccess = false;
                    migrationLogger.logError(table, "テーブル移行", ex);
                    try {
                        migrationLogger.logTableEnd(table, false);
                    } catch (IllegalStateException ignored) {
                        // A table is only active after logTableStart() succeeds.
                    }
                    /*
                     * tableResults.add(new TableResult(table, 0, 0, 0, 0, 0,
                     * false, false, ex.getClass().getSimpleName()));
                     * migrationLogger.logMigrationEnd(false);
                     */
                    throw new MigrationException(table, "テーブル移行に失敗しました", ex);
                }
            }

            Db2BatchWriter.InsertResult totals = db2BatchWriter.counts();
            MigrationResult result = new MigrationResult(
                    tables.size(),
                    tableResults.stream().mapToLong(TableResult::csvReadCount).sum(),
                    totals.conversionSuccessCount(),
                    totals.conversionFailureCount(),
                    totals.db2SuccessCount(),
                    totals.db2FailureCount(),
                    verificationSuccess,
                    verificationFailure,
                    overallSuccess,
                    List.copyOf(tableResults));

            migrationEndAttempted = true;
            migrationLogger.logMigrationEnd(overallSuccess);
            return result;

        } catch (RuntimeException | Error ex) {
            if (migrationStarted && !migrationEndAttempted) {
                migrationEndAttempted = true;

                try {
                    migrationLogger.logMigrationEnd(false);
                } catch (RuntimeException ignored) {
                    // Preserve the original migration exception.
                }
            }
            throw ex;
        } finally {
            migrationLogger.close();
        }
    }

    private TableResult migrateTable(String tableName) throws Exception {
        String table = tableName.toLowerCase(Locale.ROOT);
        Path csvFile = csvDirectory.resolve(table + ".csv");
        migrationLogger.logTableStart(table);
        if (!Files.isRegularFile(csvFile)) {
            MigrationException ex = new MigrationException(table, "CSVファイルが存在しません");
            migrationLogger.logError(table, "CSV読込", ex);
            throw ex;
        }

        Db2BatchWriter.InsertResult before = db2BatchWriter.counts();
        long csvReadCount = 0;
        boolean registrationSucceeded = false;
        boolean verificationSucceeded = false;
        String failureReason = null;

        // 1. CSV読込 + Db2登録（カーソル逐次処理・メモリ維持）
        migrationLogger.logPhaseStart(table, "CSV読込");
        boolean db2PhaseStarted = false;
        try (MigrationCsvReader.CsvCursor cursor = csvReader.openCursor(csvFile)) {
            List<String> headers = cursor.headers();
            Db2BatchWriter.validateCsvHeaders(table, headers);

            List<Db2BatchWriter.Row> batch = new ArrayList<>(batchSize);
            MigrationCsvReader.CsvRow csvRow;
            while ((csvRow = cursor.next()) != null) {
                csvReadCount++;
                batch.add(Db2BatchWriter.Row.from(table, table + ".csv", headers, csvRow));
                if (batch.size() >= batchSize) {
                    if (!db2PhaseStarted) {
                        migrationLogger.logPhaseEnd(table, "CSV読込", "ストリーム開始");
                        migrationLogger.logPhaseStart(table, "Db2登録");
                        db2PhaseStarted = true;
                    }
                    writeBatch(table, batch);
                    batch.clear();
                }
            }
            if (!db2PhaseStarted) {
                migrationLogger.logPhaseEnd(table, "CSV読込", "件数=" + csvReadCount);
                migrationLogger.logPhaseStart(table, "Db2登録");
                db2PhaseStarted = true;
            }
            if (!batch.isEmpty()) {
                writeBatch(table, batch);
                batch.clear();
            }
            migrationLogger.logCsvReadCount(table, csvReadCount);
            registrationSucceeded = true;
        } catch (Exception ex) {
            migrationLogger.logError(table, db2PhaseStarted ? "Db2登録" : "CSV読込", ex);
            throw ex;
        }

        Db2BatchWriter.InsertResult after = db2BatchWriter.counts();
        long db2Success = after.db2SuccessCount() - before.db2SuccessCount();
        migrationLogger.logDb2InsertCount(table, db2Success);
        migrationLogger.logPhaseEnd(table, "Db2登録", "成功件数=" + db2Success);

        // 2. 移行後検証
        migrationLogger.logPhaseStart(table, "移行後検証");
        VerificationOutcome outcome;
        try {
            outcome = verifyTable(table, csvFile);
        } catch (Exception ex) {
            migrationLogger.logError(table, "移行後検証", ex);
            throw ex;
        }
        verificationSucceeded = outcome.success();
        if (!outcome.success()) {
            failureReason = "移行後検証に不一致があります (不一致件数=" + outcome.mismatchCount() + ")";
            MigrationException mismatchEx = new MigrationException(table, failureReason);
            migrationLogger.logError(table, "移行後検証", mismatchEx);
            throw mismatchEx;
        }
        migrationLogger.logPhaseEnd(table, "移行後検証", "一致");

        migrationLogger.logTableEnd(table, true);
        return new TableResult(
                table,
                csvReadCount,
                after.conversionSuccessCount() - before.conversionSuccessCount(),
                after.conversionFailureCount() - before.conversionFailureCount(),
                db2Success,
                after.db2FailureCount() - before.db2FailureCount(),
                registrationSucceeded,
                verificationSucceeded,
                failureReason);
    }

    private void writeBatch(String table, List<Db2BatchWriter.Row> rows) {
        List<Db2BatchWriter.Row> batchRows = List.copyOf(rows);
        transactionTemplate.executeWithoutResult(status -> {
            db2BatchWriter.write(Chunk.of(batchRows.toArray(Db2BatchWriter.Row[]::new)));
        });
    }

    private VerificationOutcome verifyTable(String table, Path csvFile)
            throws Exception {
        List<String> orderByColumns = readOrderByColumns(table);
        String selectSql = verificationService.selectRowsSql(table, orderByColumns);
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(selectSql);
                ResultSet resultSet = statement.executeQuery()) {
            MigrationVerificationService.VerificationReport report = verificationService.verify(table, csvFile,
                    connection, resultSet);
            return new VerificationOutcome(report.matches(), report.mismatches().size());
        }
    }

    private List<String> readOrderByColumns(String table) throws IOException {
        Path sqlFile = exportTableDirectory.resolve(table + ".sql");
        if (!Files.isRegularFile(sqlFile)) {
            throw new IOException("検証用抽出SQLがありません");
        }
        String sql = Files.readString(sqlFile, StandardCharsets.UTF_8);
        Matcher matcher = ORDER_BY.matcher(sql);
        if (!matcher.find()) {
            throw new IOException("検証用抽出SQLにORDER BYがありません");
        }
        String[] parts = matcher.group(1).split(",");
        List<String> columns = new ArrayList<>(parts.length);
        for (String part : parts) {
            String column = part.trim();
            int whitespace = column.indexOf(' ');
            if (whitespace >= 0) {
                column = column.substring(0, whitespace);
            }
            column = column.replace("\"", "").replace("`", "");
            if (column.isBlank()) {
                throw new IOException("検証用ORDER BY列が不正です");
            }
            columns.add(column);
        }
        return List.copyOf(columns);
    }

    public record TableResult(
            String tableName,
            long csvReadCount,
            long conversionSuccessCount,
            long conversionFailureCount,
            long db2SuccessCount,
            long db2FailureCount,
            boolean registrationSuccess,
            boolean verificationSuccess,
            String failureReason) {
    }

    public record MigrationResult(
            int targetTableCount,
            long csvReadCount,
            long conversionSuccessCount,
            long conversionFailureCount,
            long db2SuccessCount,
            long db2FailureCount,
            long verificationSuccessCount,
            long verificationFailureCount,
            boolean success,
            List<TableResult> tableResults) {
        public MigrationResult {
            tableResults = List.copyOf(tableResults);
        }
    }

    private record VerificationOutcome(boolean success, int mismatchCount) {
    }

    public static final class MigrationException extends RuntimeException {
        private final String tableName;
        private final String operationMessage;

        MigrationException(String tableName, String operationMessage) {
            super(operationMessage);
            this.tableName = tableName;
            this.operationMessage = operationMessage;
        }

        MigrationException(String tableName, String operationMessage, Throwable cause) {
            super(operationMessage, cause);
            this.tableName = tableName;
            this.operationMessage = operationMessage;
        }

        public String tableName() {
            return tableName;
        }

        public String operationMessage() {
            return operationMessage;
        }
    }
}
