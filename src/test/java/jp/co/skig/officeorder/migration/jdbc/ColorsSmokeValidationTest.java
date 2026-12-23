package jp.co.skig.officeorder.migration.jdbc;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import jp.co.skig.officeorder.migration.csv.MigrationCsvReader;
import jp.co.skig.officeorder.migration.transform.CsvDb2Converter;
import jp.co.skig.officeorder.migration.transform.CsvDb2TableColumns;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Db2 validation environment only. The test deliberately rolls back all CSV inserts.
 * Enable manually after confirming DB2INST1.COLORS is empty and the target schema is approved.
 */
//@Disabled("手動Db2検証専用。検証先DB2INST1.COLORSが空であることを確認してから有効化してください")
class ColorsSmokeValidationTest {

    private static final String TABLE = "colors";
    private static final String CSV_FILE_NAME = "colors.csv";
    private static final String TARGET_SCHEMA = "DB2INST1";
    private static final Path CSV_PATH = Path.of("sql", "db2", "migration", "data", CSV_FILE_NAME);
    private static final Path INSERT_SQL_DIRECTORY = Path.of(
            "sql", "db2", "migration", "load", "jdbc", "insert");
    private static final String DEFAULT_JDBC_URL = "jdbc:db2://localhost:50000/OFFICEOR";

    @Test
    void readsConvertsAndWritesColorsCsvInsideRollbackOnlyTransaction() throws Exception {
        String jdbcUrl = environmentOrDefault("DB2_JDBC_URL", DEFAULT_JDBC_URL);
        String username = environmentOrDefault("DB2_USER", "db2inst1");
        String password = System.getenv("DB2_PASSWORD");
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("手動検証には環境変数 DB2_PASSWORD が必要です");
        }

        DataSource dataSource = createDataSource(jdbcUrl, username, password);
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        MigrationCsvReader csvReader = new MigrationCsvReader();
        List<Db2BatchWriter.Row> writerRows = new ArrayList<>();
        List<CsvDb2Converter.Column> columns = CsvDb2TableColumns.forTable(TABLE);

        MigrationCsvReader.CsvReadResult csvResult = csvReader.read(CSV_PATH, csvRow -> {
            // Exercise the converter's public API before opening a database transaction.
            for (int i = 0; i < columns.size(); i++) {
                CsvDb2Converter.convert(csvRow.fields().get(i), columns.get(i), csvRow.quotedFields().get(i));
            }
            writerRows.add(Db2BatchWriter.Row.from(TABLE, CSV_FILE_NAME, columns.stream()
                    .map(CsvDb2Converter.Column::name)
                    .toList(), csvRow));
        });
        Db2BatchWriter.validateCsvHeaders(TABLE, csvResult.headers());
        assertEquals(columns.size(), csvResult.headers().size(), "CSV列数とColumn定義数が一致する必要があります");
        assertEquals(csvResult.recordCount(), writerRows.size(), "CSV読込件数とWriter行数が一致する必要があります");
        assertTrue(csvResult.recordCount() > 0, "colors.csvに検証対象行が必要です");

        Db2BatchWriter writer = new Db2BatchWriter(
                dataSource,
                jdbcUrl,
                INSERT_SQL_DIRECTORY.toString(),
                TARGET_SCHEMA,
                100);
        TransactionTemplate transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        try {
            transactions.executeWithoutResult(status -> {
                Long existingRows = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM DB2INST1.COLORS", Long.class);
                if (existingRows == null || existingRows != 0L) {
                    throw new IllegalStateException(
                            "手動Smoke検証は空のDB2INST1.COLORSに限ります。既存データは変更しません");
                }
                writer.write(Chunk.of(writerRows.toArray(Db2BatchWriter.Row[]::new)));
                // No test data is committed. Check the Db2/JCC INSERT path, then undo it.
                status.setRollbackOnly();
            });
        } finally {
            writer.logSummary();
        }

        Db2BatchWriter.InsertResult counts = writer.counts();
        assertEquals(csvResult.recordCount(), counts.csvReadCount());
        assertEquals(csvResult.recordCount(), counts.conversionSuccessCount(),
            "conversionSuccessCountは変換成功したCSV行数です");
        assertEquals(0, counts.conversionFailureCount());
        assertEquals(0, counts.db2SuccessCount(), "意図的にロールバックするため永続登録件数は0です");
        assertEquals(csvResult.recordCount(), counts.db2FailureCount(),
                "意図的なロールバック件数がCSV行数と一致する必要があります");
    }

    private static DataSource createDataSource(String jdbcUrl, String username, String password) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        // Keep the driver as a class-name string because IBM JCC is runtime-scoped in pom.xml.
        dataSource.setDriverClassName("com.ibm.db2.jcc.DB2Driver");
        dataSource.setUrl(jdbcUrl);
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        return dataSource;
    }

    private static String environmentOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value.trim();
    }
}
