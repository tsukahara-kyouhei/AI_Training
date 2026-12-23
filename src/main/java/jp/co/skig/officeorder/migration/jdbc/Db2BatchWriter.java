package jp.co.skig.officeorder.migration.jdbc;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.BatchUpdateException;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import jp.co.skig.officeorder.migration.csv.MigrationCsvReader;
import jp.co.skig.officeorder.migration.transform.CsvDb2Converter;
import jp.co.skig.officeorder.migration.transform.CsvDb2Converter.Column;
import jp.co.skig.officeorder.migration.transform.CsvDb2TableColumns;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Writes one table's CSV rows using the current Spring Batch chunk transaction.
 *
 * <p>
 * Each Step must use this writer with one table at a time, and the Job must
 * chain
 * the table Steps in {@link #tableRegistrationOrder()}. Connection and
 * statement lifecycle,
 * commit, and rollback are managed by Spring.
 * </p>
 */
@Component
public class Db2BatchWriter implements ItemWriter<Db2BatchWriter.Row> {

    private static final Logger log = LoggerFactory.getLogger(Db2BatchWriter.class);
    private static final Path DEFAULT_DDL_DIRECTORY = Path.of("sql", "db2", "schema");
    /*
     * private static final Set<String> BATCH_METADATA_TABLES = Set.of(
     * "batch_job_execution", "batch_job_execution_context",
     * "batch_job_execution_params",
     * "batch_job_instance", "batch_step_execution",
     * "batch_step_execution_context");
     * private static final Set<String> BUSINESS_TABLES = businessTableNames();
     */
    private static final Set<String> MIGRATION_TABLES = migrationTableNames();
    private static final Pattern INSERT_TEMPLATE = Pattern.compile(
            "(?is)^INSERT\\s+INTO\\s+<TARGET_SCHEMA>\\.([A-Z][A-Z0-9_]*)\\s*"
                    + "\\(([^()]*)\\)\\s*VALUES\\s*\\(([^()]*)\\)\\s*;?\\s*$");
    private static final Pattern INSERT_VALUES = Pattern.compile(
            "(?is)^\\?\\s*(?:,\\s*\\?\\s*)*$");
    private static final Pattern COLUMN_LIST = Pattern.compile(
            "(?is)^[A-Z][A-Z0-9_]*(?:\\s*,\\s*[A-Z][A-Z0-9_]*)*$");
    private static final Pattern SAFE_SCHEMA = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");

    private final JdbcTemplate jdbcTemplate;
    private final Path insertSqlDirectory;
    private final String targetSchema;
    private final String datasourceUrl;
    private final int jdbcBatchSize;
    private final List<ForeignKey> foreignKeys;
    private final List<Dependency> dependencies;
    private final List<String> registrationOrder;
    private final Map<String, String> sqlCache = new ConcurrentHashMap<>();

    private final LongAdder csvReadCount = new LongAdder();
    private final LongAdder conversionSuccessCount = new LongAdder();
    private final LongAdder conversionFailureCount = new LongAdder();
    private final LongAdder db2SuccessCount = new LongAdder();
    private final LongAdder db2FailureCount = new LongAdder();

    @Autowired
    public Db2BatchWriter(
            DataSource dataSource,
            @Value("${spring.datasource.url}") String datasourceUrl,
            @Value("${app.migration.insert-sql-dir:sql/db2/migration/load/jdbc/insert}") String insertSqlDirectory,
            @Value("${app.migration.ddl-dir:sql/db2/schema}") String ddlDirectory,
            @Value("${app.migration.target-schema:DB2INST1}") String targetSchema,
            @Value("${app.migration.jdbc-batch-size:200}") int jdbcBatchSize) {
        this(new JdbcTemplate(dataSource), Path.of(insertSqlDirectory),
                Path.of(ddlDirectory), targetSchema, jdbcBatchSize, datasourceUrl);
    }

    public Db2BatchWriter(DataSource dataSource, String datasourceUrl,
            String insertSqlDirectory, String targetSchema, int jdbcBatchSize) {
        this(new JdbcTemplate(dataSource), Path.of(insertSqlDirectory),
                DEFAULT_DDL_DIRECTORY, targetSchema, jdbcBatchSize, datasourceUrl);
    }

    Db2BatchWriter(JdbcTemplate jdbcTemplate, Path insertSqlDirectory,
            String targetSchema, int jdbcBatchSize) {
        this(jdbcTemplate, insertSqlDirectory, DEFAULT_DDL_DIRECTORY,
                targetSchema, jdbcBatchSize, "jdbc:db2:");
    }

    Db2BatchWriter(JdbcTemplate jdbcTemplate, Path insertSqlDirectory, Path ddlDirectory,
            String targetSchema, int jdbcBatchSize) {
        this(jdbcTemplate, insertSqlDirectory, ddlDirectory,
                targetSchema, jdbcBatchSize, "jdbc:db2:");
    }

    private Db2BatchWriter(JdbcTemplate jdbcTemplate, Path insertSqlDirectory,
            Path ddlDirectory, String targetSchema, int jdbcBatchSize, String datasourceUrl) {
        if (jdbcTemplate == null || insertSqlDirectory == null || ddlDirectory == null) {
            throw new IllegalArgumentException("JDBC template and migration directories are required");
        }
        if (targetSchema == null || !SAFE_SCHEMA.matcher(targetSchema).matches()) {
            throw new IllegalArgumentException("Invalid Db2 schema identifier");
        }
        if (jdbcBatchSize < 1) {
            throw new IllegalArgumentException("JDBC batch size must be at least one");
        }

        DdlMetadata ddl = readDdlMetadata(ddlDirectory, targetSchema);
        this.foreignKeys = ddl.foreignKeys();
        this.dependencies = dependenciesFrom(this.foreignKeys);
        this.registrationOrder = topologicalOrder(MIGRATION_TABLES, dependencies);
        validateRegistrationOrder(registrationOrder, dependencies);
        this.jdbcTemplate = jdbcTemplate;
        this.insertSqlDirectory = insertSqlDirectory;
        this.targetSchema = targetSchema.toUpperCase(Locale.ROOT);
        this.datasourceUrl = datasourceUrl;
        this.jdbcBatchSize = jdbcBatchSize;
        log.info("Db2 migration registration plan resolved: tables={}, foreignKeys={}, dependencies={}",
                registrationOrder, foreignKeys.size(), dependencies);
    }

    /**
     * Resolves the deterministic table order from the configured Db2 DDL directory.
     */
    public static List<String> registrationOrder() {
        return registrationOrder(DEFAULT_DDL_DIRECTORY);
    }

    /** Resolves the deterministic table order from a DDL directory. */
    public static List<String> registrationOrder(Path ddlDirectory) {
        return registrationOrder(ddlDirectory, "DB2INST1");
    }

    public static List<String> registrationOrder(Path ddlDirectory, String targetSchema) {
        return topologicalOrder(MIGRATION_TABLES,
                dependenciesFrom(readDdlMetadata(ddlDirectory, targetSchema).foreignKeys()));
    }

    static List<Dependency> ddlDependencies() {
        return dependenciesFrom(readDdlMetadata(DEFAULT_DDL_DIRECTORY, "DB2INST1").foreignKeys());
    }

    static List<ForeignKey> ddlForeignKeys(Path ddlDirectory) {
        return readDdlMetadata(ddlDirectory, "DB2INST1").foreignKeys();
    }

    /**
     * Validates that a resolved order contains every business table exactly once
     * and satisfies all DDL-derived parent-before-child dependencies.
     */
    public static void validateRegistrationOrder(List<String> order) {
        validateRegistrationOrder(order, ddlDependencies());
    }

    /**
     * Returns the order resolved from the DDL directory configured for this writer.
     */
    public List<String> tableRegistrationOrder() {
        return registrationOrder;
    }

    private static void validateRegistrationOrder(List<String> order, List<Dependency> dependencies) {
        validateDependencies(order, dependencies);
        List<String> normalizedOrder = order.stream().map(Db2BatchWriter::normalizeTable).toList();
        if (!topologicalOrder(MIGRATION_TABLES, dependencies).equals(normalizedOrder)) {
            throw new IllegalArgumentException("Migration order is not the deterministic DDL-derived order");
        }
    }

    public static void validateCsvHeaders(String tableName, List<String> headers) {
        String table = normalizeTable(tableName);
        List<String> expected = CsvDb2TableColumns.forTable(table).stream()
                .map(column -> column.name().toLowerCase(Locale.ROOT))
                .toList();
        if (headers == null || !headers.stream()
                .map(header -> header == null ? "" : header.toLowerCase(Locale.ROOT))
                .toList().equals(expected)) {
            throw new IllegalArgumentException("CSV headers do not match the defined column order for " + table);
        }
    }

    /**
     * Checks duplicate/missing tables, cycles, and parent-before-child ordering.
     * Exposed for startup validation and focused tests.
     */
    public static void validateDependencies(List<String> order, List<Dependency> dependencies) {
        if (order == null || dependencies == null) {
            throw new IllegalArgumentException("Order and dependencies are required");
        }

        List<String> normalizedOrder = order.stream().map(Db2BatchWriter::normalizeTable).toList();
        Set<String> tables = new HashSet<>(normalizedOrder);
        if (tables.size() != normalizedOrder.size()) {
            throw new IllegalArgumentException("Migration order contains duplicate tables");
        }
        if (!tables.equals(MIGRATION_TABLES)) {
            throw new IllegalArgumentException("Migration order has missing or unexpected tables");
        }

        Map<String, Integer> positions = new HashMap<>();
        for (String table : normalizedOrder) {
            positions.put(table, positions.size());
        }

        for (Dependency dependency : dependencies) {
            String parent = normalizeTable(dependency.parent());
            String child = normalizeTable(dependency.child());
            if (!tables.contains(parent) || !tables.contains(child)) {
                throw new IllegalArgumentException("Dependency references a table outside the migration plan");
            }
        }

        topologicalOrder(tables, dependencies);
        for (Dependency dependency : dependencies) {
            String parent = normalizeTable(dependency.parent());
            String child = normalizeTable(dependency.child());
            if (positions.get(parent) >= positions.get(child)) {
                throw new IllegalArgumentException("Parent table must precede child table: " + parent + " -> " + child);
            }
        }
    }

    @Override
    public void write(Chunk<? extends Row> chunk) {
        if (chunk.isEmpty()) {
            return;
        }
        if (datasourceUrl == null || !datasourceUrl.startsWith("jdbc:db2:")) {
            throw new IllegalStateException("Db2 migration requires a jdbc:db2: datasource URL");
        }
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Db2BatchWriter must run inside a Spring Batch chunk transaction");
        }

        List<? extends Row> rows = chunk.getItems();
        String table = normalizeTable(rows.get(0).tableName());
        String sourceCsvFileName = rows.get(0).csvFileName();
        String csvFile = safeCsvFileName(table, sourceCsvFileName);
        for (Row row : rows) {
            if (!table.equals(normalizeTable(row.tableName()))
                    || !sourceCsvFileName.equals(row.csvFileName())) {
                throw new IllegalArgumentException("A chunk must contain rows from one table and one CSV file");
            }
        }
        if (!registrationOrder.contains(table)) {
            throw new IllegalArgumentException("Table is not a migration target: " + table);
        }

        List<Column> columns = CsvDb2TableColumns.forTable(table);
        String sql = sqlCache.computeIfAbsent(table, this::loadAndValidateInsert);
        csvReadCount.add(rows.size());

        TransactionWriteCounts transactionCounts = new TransactionWriteCounts();
        log.info("Starting Db2 INSERT chunk: table={}, csv={}, chunkRows={}", table, csvFile, rows.size());
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    // Counts become successful only after the Spring-managed chunk commits.
                    db2SuccessCount.add(transactionCounts.executedRows());
                } else {
                    // Every row submitted to executeBatch() in a rolled-back chunk failed to
                    // persist.
                    db2FailureCount.add(transactionCounts.attemptedRows());
                }
                log.info("Db2 INSERT chunk completed: table={}, csv={}, outcome={}, chunkRows={}, counts={}",
                        table, csvFile, status == STATUS_COMMITTED ? "committed" : "rolled-back",
                        rows.size(), counts());
            }
        });

        for (int start = 0; start < rows.size(); start += jdbcBatchSize) {
            int end = Math.min(start + jdbcBatchSize, rows.size());
            List<? extends Row> batch = rows.subList(start, end);
            try {
                int[] updateCounts = jdbcTemplate.execute(sql,
                        (PreparedStatementCallback<int[]>) statement -> executeBatch(
                                statement, batch, columns, transactionCounts));
                validateUpdateCounts(updateCounts, batch.size());
                transactionCounts.addExecutedRows(batch.size());
            } catch (RuntimeException ex) {
                if (containsSQLException(ex)) {
                    logDatabaseFailure(table, csvFile, batch, ex);
                    SQLException sqlException = findSQLException(ex);
                    throw new Db2BatchWriteException("Db2 INSERT failed; see the sanitized migration log",
                            safeSqlState(sqlException == null ? null : sqlException.getSQLState()),
                            sqlException == null ? 0 : sqlException.getErrorCode(),
                            sqlException == null ? ex.getClass().getName() : sqlException.getClass().getName());
                }
                if (ex instanceof IllegalArgumentException) {
                    throw ex;
                }
                String failedRecords = ex instanceof InvalidBatchUpdateCountsException countsException
                        ? failedRecordRange(batch, countsException.updateCounts())
                        : "失敗レコード特定不可";
                log.error("Db2 batch processing failed: table={}, csv={}, records={}, exceptionType={}, reason={}",
                        table, csvFile, failedRecords,
                        ex.getClass().getSimpleName(), "JDBCバッチ処理に失敗しました");
                throw new Db2BatchWriteException("Db2 JDBC batch failed; see the sanitized migration log",
                        "unknown", 0, ex.getClass().getName());
            }
        }
    }

    /**
     * Returns row counts observed by this writer instance; they are not
     * restart-persistent.
     */
    public InsertResult counts() {
        return new InsertResult(csvReadCount.sum(), conversionSuccessCount.sum(),
                conversionFailureCount.sum(), db2SuccessCount.sum(), db2FailureCount.sum());
    }

    public void resetCounts() {
        csvReadCount.reset();
        conversionSuccessCount.reset();
        conversionFailureCount.reset();
        db2SuccessCount.reset();
        db2FailureCount.reset();
    }

    public void logSummary() {
        log.info("Db2 migration counts: {}", counts());
    }

    private int[] executeBatch(PreparedStatement statement, List<? extends Row> batch,
            List<Column> columns, TransactionWriteCounts transactionCounts) throws SQLException {
        for (Row row : batch) {
            try {
                CsvDb2Converter.bindRow(statement, 1, row.fields(), row.quotedFields(), columns);
                conversionSuccessCount.increment();
            } catch (IllegalArgumentException ex) {
                conversionFailureCount.increment();
                log.error("CSV conversion failed: table={}, csv={}, record={}, exceptionType={}, reason={}",
                        row.tableName(), row.csvFileName(), row.recordNumber(),
                        ex.getClass().getSimpleName(), safeMessage(ex));
                throw ex;
            }
            statement.addBatch();
        }
        // A row is a Db2 attempt only once its prepared batch is about to be executed.
        transactionCounts.addAttemptedRows(batch.size());
        return statement.executeBatch();
    }

    String loadAndValidateInsert(String table) {
        String normalizedTable = normalizeTable(table);
        if (!registrationOrder.contains(normalizedTable)) {
            throw new IllegalArgumentException("Table is not a migration target");
        }
        Path sqlPath = insertSqlDirectory.resolve(normalizedTable + ".sql");
        final String template;
        try {
            template = Files.readString(sqlPath, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read the approved INSERT template");
        }

        String statement = removeLeadingComments(template).trim();
        Matcher matcher = INSERT_TEMPLATE.matcher(statement);
        if (!matcher.matches()) {
            throw new IllegalStateException("INSERT template must contain exactly one approved INSERT statement");
        }
        String templateTable = matcher.group(1).toLowerCase(Locale.ROOT);
        if (!normalizedTable.equals(templateTable)) {
            throw new IllegalStateException("INSERT template target table does not match the migration table");
        }

        String columnList = matcher.group(2).trim();
        if (!COLUMN_LIST.matcher(columnList).matches()) {
            throw new IllegalStateException("INSERT template contains an invalid column list");
        }
        List<String> sqlColumns = splitColumns(columnList);
        List<String> configuredColumns = CsvDb2TableColumns.forTable(normalizedTable).stream()
                .map(column -> column.name().toUpperCase(Locale.ROOT))
                .toList();
        if (!sqlColumns.equals(configuredColumns)) {
            throw new IllegalStateException("INSERT template columns do not match the approved column definition");
        }

        String values = matcher.group(3).trim();
        if (!INSERT_VALUES.matcher(values).matches()) {
            throw new IllegalStateException("INSERT template VALUES must contain only parameter placeholders");
        }
        long placeholders = values.chars().filter(character -> character == '?').count();
        if (placeholders != configuredColumns.size()) {
            throw new IllegalStateException("INSERT placeholder count does not match the approved column definition");
        }
        String executableSql = statement.endsWith(";")
            ? statement.substring(0, statement.length() - 1).trim()
            : statement;
        return executableSql.replace("<TARGET_SCHEMA>", targetSchema);
    }

    private String removeLeadingComments(String template) {
        int offset = 0;
        while (offset < template.length()) {
            while (offset < template.length() && Character.isWhitespace(template.charAt(offset))) {
                offset++;
            }
            if (template.startsWith("--", offset)) {
                offset += 2;
                while (offset < template.length()
                        && template.charAt(offset) != '\n' && template.charAt(offset) != '\r') {
                    offset++;
                }
                if (offset < template.length() && template.charAt(offset) == '\r') {
                    offset++;
                    if (offset < template.length() && template.charAt(offset) == '\n') {
                        offset++;
                    }
                } else if (offset < template.length()) {
                    offset++;
                }
                continue;
            }
            if (template.startsWith("/*", offset)) {
                int commentStart = offset;
                offset += 2;
                int depth = 1;
                while (offset < template.length() && depth > 0) {
                    if (template.startsWith("/*", offset)) {
                        depth++;
                        offset += 2;
                    } else if (template.startsWith("*/", offset)) {
                        depth--;
                        offset += 2;
                    } else {
                        offset++;
                    }
                }
                if (depth != 0) {
                    throw new IllegalStateException("INSERT template contains an unclosed leading comment");
                }
                if (offset <= commentStart) {
                    throw new IllegalStateException("INSERT template contains an invalid leading comment");
                }
                continue;
            }
            if (offset == template.length()) {
                return "";
            }
            break;
        }
        return template.substring(offset);
    }

    private List<String> splitColumns(String columns) {
        List<String> result = new ArrayList<>();
        for (String column : columns.split(",")) {
            result.add(column.trim().toUpperCase(Locale.ROOT));
        }
        return List.copyOf(result);
    }

    void validateUpdateCounts(int[] updateCounts, int expectedCount) {
        if (updateCounts == null || updateCounts.length != expectedCount) {
            throw new InvalidBatchUpdateCountsException(updateCounts,
                    "Db2 returned an unexpected JDBC batch update count");
        }
        for (int updateCount : updateCounts) {
            if (updateCount == Statement.SUCCESS_NO_INFO) {
                continue;
            }
            if (updateCount != 1) {
                throw new InvalidBatchUpdateCountsException(updateCounts,
                        "Db2 returned an invalid INSERT JDBC batch update count");
            }
        }
    }

    private void logDatabaseFailure(String table, String csvFile, List<? extends Row> batch, Throwable error) {
        SQLException sqlException = findSQLException(error);
        String sqlState = sqlException == null ? "unknown" : safeSqlState(sqlException.getSQLState());
        int errorCode = sqlException == null ? 0 : sqlException.getErrorCode();
        BatchUpdateException batchException = findBatchUpdateException(error);
        String failedRecords = failedRecordRange(batch, batchException);
        String exceptionType = sqlException == null
                ? error.getClass().getSimpleName()
                : sqlException.getClass().getSimpleName();
        log.error(
                "Db2 INSERT failed: table={}, csv={}, records={}, SQLState={}, errorCode={}, exceptionType={}, reason={}",
                table, csvFile, failedRecords, sqlState, errorCode, exceptionType,
                "JDBC INSERTに失敗しました");
    }

    String failedRecordRange(List<? extends Row> batch, BatchUpdateException exception) {
        return exception == null ? "失敗レコード特定不可"
                : failedRecordRange(batch, exception.getUpdateCounts());
    }

    private String failedRecordRange(List<? extends Row> batch, int[] updateCounts) {
        if (batch == null || batch.isEmpty() || updateCounts == null
                || updateCounts.length != batch.size()) {
            return "失敗レコード特定不可";
        }
        List<String> failedRecords = new ArrayList<>();
        for (int i = 0; i < updateCounts.length; i++) {
            if (updateCounts[i] == Statement.EXECUTE_FAILED) {
                failedRecords.add(Long.toString(batch.get(i).recordNumber()));
            }
        }
        return failedRecords.isEmpty() ? "失敗レコード特定不可" : String.join(",", failedRecords);
    }

    private SQLException findSQLException(Throwable error) {
        BatchUpdateException batchException = findBatchUpdateException(error);
        if (batchException != null) {
            return batchException;
        }
        for (Throwable current : throwableGraph(error)) {
            if (current instanceof SQLException sqlException) {
                return sqlException;
            }
        }
        return null;
    }

    BatchUpdateException findBatchUpdateException(Throwable error) {
        for (Throwable current : throwableGraph(error)) {
            if (current instanceof BatchUpdateException batchUpdateException) {
                return batchUpdateException;
            }
        }
        return null;
    }

    private List<Throwable> throwableGraph(Throwable error) {
        if (error == null) {
            return List.of();
        }
        List<Throwable> result = new ArrayList<>();
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Throwable> pending = new ArrayDeque<>();
        pending.add(error);
        while (!pending.isEmpty()) {
            Throwable current = pending.removeFirst();
            if (!visited.add(current)) {
                continue;
            }
            result.add(current);
            if (current.getCause() != null) {
                pending.addLast(current.getCause());
            }
            for (Throwable suppressed : current.getSuppressed()) {
                if (suppressed != null) {
                    pending.addLast(suppressed);
                }
            }
            if (current instanceof SQLException sqlException
                    && sqlException.getNextException() != null) {
                pending.addLast(sqlException.getNextException());
            }
        }
        return result;
    }

    private boolean containsSQLException(Throwable error) {
        return findSQLException(error) != null;
    }

    private String safeSqlState(String sqlState) {
        return sqlState != null && sqlState.matches("[A-Za-z0-9]{5}")
                ? sqlState
                : "unknown";
    }

    String safeCsvFileName(String table, String csvFileName) {
        String expectedName = table + ".csv";
        if (csvFileName != null && !csvFileName.chars().anyMatch(Character::isISOControl)
                && expectedName.equalsIgnoreCase(csvFileName)) {
            return expectedName;
        }
        return "<csv-name-omitted>";
    }

    String safeMessage(Throwable ignored) {
        return "CSV値を定義済みのDb2型へ変換できませんでした";
    }

    /*
     * private static Set<String> businessTableNames() {
     * Set<String> tables = new HashSet<>(CsvDb2TableColumns.tableNames());
     * tables.removeAll(BATCH_METADATA_TABLES);
     * if (tables.size() != 28) {
     * throw new
     * IllegalStateException("CsvDb2TableColumns must define exactly 28 business tables"
     * );
     * }
     * return Collections.unmodifiableSet(tables);
     * }
     */
    private static Set<String> migrationTableNames() {
        Set<String> tables = new HashSet<>(CsvDb2TableColumns.tableNames());

        if (tables.size() != 34) {
            throw new IllegalStateException(
                    "CsvDb2TableColumns must define exactly 34 migration tables");
        }

        if (CsvDb2TableColumns.columnCount() <= 0) {
            throw new IllegalStateException(
                    "CsvDb2TableColumns must define column definitions");
        }

        return Collections.unmodifiableSet(tables);
    }

    private static DdlMetadata readDdlMetadata(Path ddlDirectory, String targetSchema) {
        if (ddlDirectory == null || targetSchema == null || !SAFE_SCHEMA.matcher(targetSchema).matches()) {
            throw new IllegalArgumentException("A valid DDL directory and target schema are required");
        }
        if (!Files.isDirectory(ddlDirectory)) {
            throw new IllegalStateException("Db2 DDL directory is unavailable");
        }

        Set<String> createdTables = new HashSet<>();
        List<ForeignKey> parsedForeignKeys = new ArrayList<>();
        try (var files = Files.list(ddlDirectory)) {
            List<Path> ddlFiles = files
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".sql"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
            if (ddlFiles.isEmpty()) {
                throw new IllegalStateException("Db2 DDL directory contains no SQL files");
            }
            for (Path ddlFile : ddlFiles) {
                String source = Files.readString(ddlFile, StandardCharsets.UTF_8);
                for (List<Token> statement : tokenizeStatements(source)) {
                    if (startsWith(statement, "CREATE", "TABLE")) {
                        ParsedName table = parseQualifiedName(statement, 2);
                        validateDdlSchema(table, targetSchema);
                        if (!createdTables.add(table.name())) {
                            throw new IllegalStateException("Db2 DDL defines a table more than once: " + table.name());
                        }
                        int open = table.nextIndex();
                        if (!isSymbol(statement, open, "(")) {
                            throw new IllegalStateException("Db2 CREATE TABLE has no column definition");
                        }
                        int close = matchingParenthesis(statement, open);
                        for (List<Token> definition : splitTopLevel(statement.subList(open + 1, close), ",")) {
                            ForeignKey foreignKey = parseForeignKeyDefinition(
                                    definition, table.name(), targetSchema);
                            if (foreignKey != null) {
                                parsedForeignKeys.add(foreignKey);
                            }
                        }
                    } else if (startsWith(statement, "ALTER", "TABLE")) {
                        boolean hasForeignKey = false;
                        for (int i = 2; i + 1 < statement.size(); i++) {
                            if (isKeyword(statement.get(i), "FOREIGN")
                                    && isKeyword(statement.get(i + 1), "KEY")) {
                                hasForeignKey = true;
                                break;
                            }
                        }
                        if (!hasForeignKey) {
                            continue;
                        }
                        ParsedName child = parseQualifiedName(statement, 2);
                        validateDdlSchema(child, targetSchema);
                        for (int i = child.nextIndex(); i < statement.size(); i++) {
                            if (isKeyword(statement.get(i), "FOREIGN")
                                    && i + 1 < statement.size()
                                    && isKeyword(statement.get(i + 1), "KEY")) {
                                parsedForeignKeys.add(parseForeignKeyAt(
                                        statement, i, child.name(), targetSchema));
                            }
                        }
                    }
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read Db2 DDL files");
        }

        if (!createdTables.containsAll(MIGRATION_TABLES)) {
            Set<String> missing = new HashSet<>(MIGRATION_TABLES);
            missing.removeAll(createdTables);
            throw new IllegalStateException("Db2 DDL is missing migration tables: " + new java.util.TreeSet<>(missing));
        }
        List<ForeignKey> migrationForeignKeys = parsedForeignKeys.stream()
                .filter(foreignKey -> MIGRATION_TABLES.contains(foreignKey.childTable())
                        || MIGRATION_TABLES.contains(foreignKey.parentTable()))
                .toList();
        for (ForeignKey foreignKey : migrationForeignKeys) {
            if (!MIGRATION_TABLES.contains(foreignKey.childTable())
                    || !MIGRATION_TABLES.contains(foreignKey.parentTable())) {
                throw new IllegalStateException(
                        "A migration foreign key references a table outside " + "the migration scope: "
                                + foreignKey);
            }
        }
        return new DdlMetadata(Set.copyOf(createdTables), migrationForeignKeys);
    }

    private static List<List<Token>> tokenizeStatements(String source) {
        List<List<Token>> statements = new ArrayList<>();
        List<Token> current = new ArrayList<>();
        int offset = 0;
        while (offset < source.length()) {
            char character = source.charAt(offset);
            if (Character.isWhitespace(character)) {
                offset++;
                continue;
            }
            if (character == '-' && offset + 1 < source.length() && source.charAt(offset + 1) == '-') {
                offset += 2;
                while (offset < source.length() && source.charAt(offset) != '\n' && source.charAt(offset) != '\r') {
                    offset++;
                }
                continue;
            }
            if (character == '/' && offset + 1 < source.length() && source.charAt(offset + 1) == '*') {
                offset += 2;
                int depth = 1;
                while (offset < source.length() && depth > 0) {
                    if (offset + 1 < source.length()
                            && source.charAt(offset) == '/' && source.charAt(offset + 1) == '*') {
                        depth++;
                        offset += 2;
                    } else if (offset + 1 < source.length()
                            && source.charAt(offset) == '*' && source.charAt(offset + 1) == '/') {
                        depth--;
                        offset += 2;
                    } else {
                        offset++;
                    }
                }
                if (depth != 0) {
                    throw new IllegalStateException("Db2 DDL contains an unclosed block comment");
                }
                continue;
            }
            if (character == '\'') {
                offset++;
                boolean closed = false;
                while (offset < source.length()) {
                    if (source.charAt(offset) == '\'') {
                        if (offset + 1 < source.length() && source.charAt(offset + 1) == '\'') {
                            offset += 2;
                        } else {
                            offset++;
                            closed = true;
                            break;
                        }
                    } else {
                        offset++;
                    }
                }
                if (!closed) {
                    throw new IllegalStateException("Db2 DDL contains an unclosed string literal");
                }
                current.add(new Token("", TokenKind.STRING, false));
                continue;
            }
            if (character == '"') {
                StringBuilder identifier = new StringBuilder();
                offset++;
                boolean closed = false;
                while (offset < source.length()) {
                    if (source.charAt(offset) == '"') {
                        if (offset + 1 < source.length() && source.charAt(offset + 1) == '"') {
                            identifier.append('"');
                            offset += 2;
                        } else {
                            offset++;
                            closed = true;
                            break;
                        }
                    } else {
                        identifier.append(source.charAt(offset++));
                    }
                }
                if (!closed) {
                    throw new IllegalStateException("Db2 DDL contains an unclosed quoted identifier");
                }
                current.add(new Token(identifier.toString(), TokenKind.IDENTIFIER, true));
                continue;
            }
            if (Character.isLetterOrDigit(character) || character == '_' || character == '$'
                    || character == '#' || character == '@') {
                int start = offset++;
                while (offset < source.length()) {
                    char next = source.charAt(offset);
                    if (!Character.isLetterOrDigit(next) && next != '_' && next != '$'
                            && next != '#' && next != '@') {
                        break;
                    }
                    offset++;
                }
                current.add(new Token(source.substring(start, offset), TokenKind.IDENTIFIER, false));
                continue;
            }
            offset++;
            if (character == ';') {
                if (!current.isEmpty()) {
                    statements.add(List.copyOf(current));
                    current.clear();
                }
            } else {
                current.add(new Token(String.valueOf(character), TokenKind.SYMBOL, false));
            }
        }
        if (!current.isEmpty()) {
            statements.add(List.copyOf(current));
        }
        return List.copyOf(statements);
    }

    private static ForeignKey parseForeignKeyDefinition(
            List<Token> definition, String childTable, String targetSchema) {
        for (int i = 0; i + 1 < definition.size(); i++) {
            if (isKeyword(definition.get(i), "FOREIGN") && isKeyword(definition.get(i + 1), "KEY")) {
                return parseForeignKeyAt(definition, i, childTable, targetSchema);
            }
        }
        for (int i = 0; i < definition.size(); i++) {
            if (isKeyword(definition.get(i), "REFERENCES")) {
                if (definition.isEmpty() || definition.get(0).kind() != TokenKind.IDENTIFIER) {
                    throw new IllegalStateException("Db2 inline foreign key has no child column");
                }
                return parseReference(definition, i, childTable,
                        List.of(normalizeIdentifier(definition.get(0))), targetSchema);
            }
        }
        return null;
    }

    private static ForeignKey parseForeignKeyAt(
            List<Token> tokens, int foreignIndex, String childTable, String targetSchema) {
        int columnsOpen = foreignIndex + 2;
        if (!isSymbol(tokens, columnsOpen, "(")) {
            throw new IllegalStateException("Db2 FOREIGN KEY has no child-column list");
        }
        int columnsClose = matchingParenthesis(tokens, columnsOpen);
        List<String> childColumns = parseIdentifierList(tokens.subList(columnsOpen + 1, columnsClose));
        int references = findKeyword(tokens, "REFERENCES", columnsClose + 1);
        if (references < 0) {
            throw new IllegalStateException("Db2 FOREIGN KEY has no REFERENCES clause");
        }
        return parseReference(tokens, references, childTable, childColumns, targetSchema);
    }

    private static ForeignKey parseReference(
            List<Token> tokens, int referencesIndex, String childTable,
            List<String> childColumns, String targetSchema) {
        ParsedName parent = parseQualifiedName(tokens, referencesIndex + 1);
        validateDdlSchema(parent, targetSchema);
        int parentOpen = parent.nextIndex();
        if (!isSymbol(tokens, parentOpen, "(")) {
            throw new IllegalStateException("Db2 REFERENCES clause has no referenced-column list");
        }
        int parentClose = matchingParenthesis(tokens, parentOpen);
        List<String> parentColumns = parseIdentifierList(tokens.subList(parentOpen + 1, parentClose));
        if (childColumns.size() != parentColumns.size()) {
            throw new IllegalStateException("Db2 foreign-key column counts do not match");
        }
        return new ForeignKey(childTable, parent.name(), childColumns, parentColumns);
    }

    private static ParsedName parseQualifiedName(List<Token> tokens, int start) {
        if (start >= tokens.size() || tokens.get(start).kind() != TokenKind.IDENTIFIER) {
            throw new IllegalStateException("Db2 DDL contains an invalid table identifier");
        }
        String first = normalizeIdentifier(tokens.get(start));
        if (isSymbol(tokens, start + 1, ".")) {
            if (start + 2 >= tokens.size() || tokens.get(start + 2).kind() != TokenKind.IDENTIFIER) {
                throw new IllegalStateException("Db2 DDL contains an invalid qualified table identifier");
            }
            if (isSymbol(tokens, start + 3, ".")) {
                throw new IllegalStateException("Three-part Db2 table names are not supported in migration DDL");
            }
            return new ParsedName(first, tokens.get(start).quoted(),
                    normalizeIdentifier(tokens.get(start + 2)), start + 3);
        }
        return new ParsedName(null, false, first, start + 1);
    }

    private static List<String> parseIdentifierList(List<Token> tokens) {
        List<String> identifiers = new ArrayList<>();
        boolean expectIdentifier = true;
        for (Token token : tokens) {
            if (expectIdentifier && token.kind() == TokenKind.IDENTIFIER) {
                identifiers.add(normalizeIdentifier(token));
                expectIdentifier = false;
            } else if (!expectIdentifier && token.kind() == TokenKind.SYMBOL && token.text().equals(",")) {
                expectIdentifier = true;
            } else {
                throw new IllegalStateException("Db2 foreign-key column list is malformed");
            }
        }
        if (identifiers.isEmpty() || expectIdentifier) {
            throw new IllegalStateException("Db2 foreign-key column list is empty or incomplete");
        }
        return List.copyOf(identifiers);
    }

    private static List<List<Token>> splitTopLevel(List<Token> tokens, String delimiter) {
        List<List<Token>> result = new ArrayList<>();
        List<Token> current = new ArrayList<>();
        int depth = 0;
        for (Token token : tokens) {
            if (token.kind() == TokenKind.SYMBOL && token.text().equals("(")) {
                depth++;
            } else if (token.kind() == TokenKind.SYMBOL && token.text().equals(")")) {
                depth--;
                if (depth < 0) {
                    throw new IllegalStateException("Db2 CREATE TABLE parentheses are unbalanced");
                }
            }
            if (depth == 0 && token.kind() == TokenKind.SYMBOL && token.text().equals(delimiter)) {
                result.add(List.copyOf(current));
                current.clear();
            } else {
                current.add(token);
            }
        }
        if (depth != 0) {
            throw new IllegalStateException("Db2 CREATE TABLE parentheses are unbalanced");
        }
        if (!current.isEmpty()) {
            result.add(List.copyOf(current));
        }
        return List.copyOf(result);
    }

    private static int matchingParenthesis(List<Token> tokens, int open) {
        if (!isSymbol(tokens, open, "(")) {
            throw new IllegalStateException("Db2 DDL has an invalid parenthesis structure");
        }
        int depth = 0;
        for (int i = open; i < tokens.size(); i++) {
            if (isSymbol(tokens, i, "(")) {
                depth++;
            } else if (isSymbol(tokens, i, ")") && --depth == 0) {
                return i;
            }
        }
        throw new IllegalStateException("Db2 DDL contains an unclosed parenthesis");
    }

    private static int findKeyword(List<Token> tokens, String keyword, int start) {
        for (int i = start; i < tokens.size(); i++) {
            if (isKeyword(tokens.get(i), keyword)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean startsWith(List<Token> tokens, String first, String second) {
        return tokens.size() >= 2 && isKeyword(tokens.get(0), first) && isKeyword(tokens.get(1), second);
    }

    private static boolean isKeyword(Token token, String keyword) {
        return token.kind() == TokenKind.IDENTIFIER && !token.quoted()
                && token.text().equalsIgnoreCase(keyword);
    }

    private static boolean isSymbol(List<Token> tokens, int index, String symbol) {
        return index >= 0 && index < tokens.size()
                && tokens.get(index).kind() == TokenKind.SYMBOL && tokens.get(index).text().equals(symbol);
    }

    private static String normalizeIdentifier(Token token) {
        return token.quoted() ? token.text() : token.text().toLowerCase(Locale.ROOT);
    }

    private static void validateDdlSchema(ParsedName name, String targetSchema) {
        String schema = name.schema();
        boolean matches = schema == null || (name.schemaQuoted()
                ? schema.equals(targetSchema.toUpperCase(Locale.ROOT))
                : schema.equalsIgnoreCase(targetSchema));
        if (!matches) {
            throw new IllegalStateException("Db2 DDL contains a table outside the configured target schema");
        }
    }

    private static List<Dependency> dependenciesFrom(List<ForeignKey> foreignKeys) {
        return foreignKeys.stream()
                .map(foreignKey -> new Dependency(foreignKey.parentTable(), foreignKey.childTable()))
                .distinct()
                .sorted(Comparator.comparing(Dependency::parent).thenComparing(Dependency::child))
                .toList();
    }

    private static List<String> topologicalOrder(Set<String> tables, List<Dependency> dependencies) {
        Map<String, Set<String>> children = new HashMap<>();
        Map<String, Integer> inDegree = new HashMap<>();
        for (String table : tables) {
            children.put(table, new HashSet<>());
            inDegree.put(table, 0);
        }
        for (Dependency dependency : dependencies) {
            String parent = normalizeTable(dependency.parent());
            String child = normalizeTable(dependency.child());
            if (!tables.contains(parent) || !tables.contains(child)) {
                throw new IllegalArgumentException("Dependency references a table outside the migration plan");
            }
            if (children.get(parent).add(child)) {
                inDegree.compute(child, (ignored, value) -> value + 1);
            }
        }

        PriorityQueue<String> ready = new PriorityQueue<>();
        inDegree.forEach((table, degree) -> {
            if (degree == 0) {
                ready.add(table);
            }
        });
        List<String> order = new ArrayList<>(tables.size());
        while (!ready.isEmpty()) {
            String parent = ready.remove();
            order.add(parent);
            for (String child : children.get(parent)) {
                int remaining = inDegree.compute(child, (ignored, degree) -> degree - 1);
                if (remaining == 0) {
                    ready.add(child);
                }
            }
        }
        if (order.size() != tables.size()) {
            Set<String> unresolvedTables = new java.util.TreeSet<>();
            inDegree.forEach((table, degree) -> {
                if (degree > 0) {
                    unresolvedTables.add(table);
                }
            });
            List<String> cycle = findCycle(children, unresolvedTables);
            List<Dependency> cycleEdges = java.util.stream.IntStream.range(0, cycle.size() - 1)
                    .mapToObj(index -> new Dependency(cycle.get(index), cycle.get(index + 1)))
                    .sorted(Comparator.comparing(Dependency::parent).thenComparing(Dependency::child))
                    .toList();
            throw new IllegalArgumentException("DDL dependency cycle: " + String.join(" -> ", cycle)
                    + "; edges " + cycleEdges);
        }
        return List.copyOf(order);
    }

    private static List<String> findCycle(Map<String, Set<String>> children, Set<String> candidates) {
        Map<String, Integer> colors = new HashMap<>();
        List<String> path = new ArrayList<>();
        for (String table : new java.util.TreeSet<>(candidates)) {
            if (colors.getOrDefault(table, 0) == 0
                    && findCycle(table, children, candidates, colors, path)) {
                return List.copyOf(path);
            }
        }
        throw new IllegalStateException("Unable to identify a cycle in an unsortable DDL dependency graph");
    }

    private static boolean findCycle(String table, Map<String, Set<String>> children,
            Set<String> candidates, Map<String, Integer> colors, List<String> path) {
        colors.put(table, 1);
        path.add(table);
        for (String child : new java.util.TreeSet<>(children.get(table))) {
            if (!candidates.contains(child)) {
                continue;
            }
            int color = colors.getOrDefault(child, 0);
            if (color == 0 && findCycle(child, children, candidates, colors, path)) {
                return true;
            }
            if (color == 1) {
                int cycleStart = path.indexOf(child);
                List<String> cycle = new ArrayList<>(path.subList(cycleStart, path.size()));
                cycle.add(child);
                path.clear();
                path.addAll(cycle);
                return true;
            }
        }
        path.remove(path.size() - 1);
        colors.put(table, 2);
        return false;
    }

    private static String normalizeTable(String table) {
        if (table == null || table.isBlank()) {
            throw new IllegalArgumentException("Table name is required");
        }
        return table.toLowerCase(Locale.ROOT);
    }

    public record Row(String tableName, String csvFileName, long recordNumber,
            List<String> fields, List<Boolean> quotedFields) {
        public Row {
            tableName = normalizeTable(tableName);
            if (csvFileName == null || csvFileName.isBlank()) {
                throw new IllegalArgumentException("CSV file name is required");
            }
            if (recordNumber < 1) {
                throw new IllegalArgumentException("CSV record number must be positive");
            }
            fields = List.copyOf(fields);
            quotedFields = List.copyOf(quotedFields);
            if (fields.size() != quotedFields.size()) {
                throw new IllegalArgumentException("CSV fields and quote flags must have equal sizes");
            }
        }

        public static Row from(String tableName, String csvFileName,
                List<String> headers, MigrationCsvReader.CsvRow csvRow) {
            validateCsvHeaders(tableName, headers);
            return new Row(tableName, csvFileName, csvRow.recordNumber(),
                    csvRow.fields(), csvRow.quotedFields());
        }
    }

    public record Dependency(String parent, String child) {
        public Dependency {
            parent = normalizeTable(parent);
            child = normalizeTable(child);
        }
    }

    public record ForeignKey(String childTable, String parentTable,
            List<String> childColumns, List<String> parentColumns) {
        public ForeignKey {
            if (childTable == null || childTable.isBlank()
                    || parentTable == null || parentTable.isBlank()) {
                throw new IllegalArgumentException("Foreign-key table names must be non-empty");
            }
            childColumns = List.copyOf(childColumns);
            parentColumns = List.copyOf(parentColumns);
            if (childColumns.isEmpty() || childColumns.size() != parentColumns.size()) {
                throw new IllegalArgumentException("Foreign-key column lists must be non-empty and have equal sizes");
            }
        }
    }

    private record DdlMetadata(Set<String> tables, List<ForeignKey> foreignKeys) {
        private DdlMetadata {
            tables = Set.copyOf(tables);
            foreignKeys = List.copyOf(foreignKeys);
        }
    }

    private record ParsedName(String schema, boolean schemaQuoted, String name, int nextIndex) {
    }

    private enum TokenKind {
        IDENTIFIER,
        STRING,
        SYMBOL
    }

    private record Token(String text, TokenKind kind, boolean quoted) {
    }

    /**
     * Per-writer observed counts. Read/conversion counts describe processing
     * attempts;
     * Db2 successes and failures are finalized only after chunk transaction
     * completion.
     */
    public record InsertResult(long csvReadCount, long conversionSuccessCount,
            long conversionFailureCount, long db2SuccessCount, long db2FailureCount) {
    }

    public static final class Db2BatchWriteException extends RuntimeException {
        private final String sqlState;
        private final int errorCode;
        private final String databaseExceptionType;

        private Db2BatchWriteException(String message, String sqlState,
                int errorCode, String databaseExceptionType) {
            super(message);
            this.sqlState = sqlState;
            this.errorCode = errorCode;
            this.databaseExceptionType = databaseExceptionType;
        }

        public String sqlState() {
            return sqlState;
        }

        public int errorCode() {
            return errorCode;
        }

        public String databaseExceptionType() {
            return databaseExceptionType;
        }
    }

    private static final class TransactionWriteCounts {
        private long attemptedRows;
        private long executedRows;

        private synchronized void addAttemptedRows(long rows) {
            attemptedRows += rows;
        }

        private synchronized void addExecutedRows(long rows) {
            executedRows += rows;
        }

        private synchronized long attemptedRows() {
            return attemptedRows;
        }

        private synchronized long executedRows() {
            return executedRows;
        }
    }

    private static final class InvalidBatchUpdateCountsException extends IllegalStateException {
        private final int[] updateCounts;

        private InvalidBatchUpdateCountsException(int[] updateCounts, String message) {
            super(message);
            this.updateCounts = updateCounts == null ? null : updateCounts.clone();
        }

        private int[] updateCounts() {
            return updateCounts == null ? null : updateCounts.clone();
        }
    }
}
