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
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
 * <p>Each Step must use this writer with one table at a time, and the Job must chain
 * the table Steps in {@link #registrationOrder()}. Connection and statement lifecycle,
 * commit, and rollback are managed by Spring.</p>
 */
@Component
public class Db2BatchWriter implements ItemWriter<Db2BatchWriter.Row> {

    private static final Logger log = LoggerFactory.getLogger(Db2BatchWriter.class);
    private static final Pattern INSERT_TEMPLATE = Pattern.compile(
            "(?is)INSERT\\s+INTO\\s+<TARGET_SCHEMA>\\.([A-Z0-9_]+)\\s*\\((.*?)\\)\\s*VALUES\\s*\\((.*?)\\)");
    private static final Pattern SAFE_SCHEMA = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");

    private static final List<List<String>> PHASES = List.of(
            List.of("announcements", "members", "products", "colors",
                    "desk_top_shapes", "desk_tastes", "chair_functions", "chair_materials",
                    "chair_tastes", "storage_usages", "storage_tastes", "tax_rates",
                    "coupons", "order_number_counters"),
            List.of("inquiries", "member_additional_addresses", "product_review",
                    "product_variants", "product_desk_attributes", "product_chair_attributes",
                    "product_storage_attributes", "popular_product_rankings",
                    "recommended_related_products", "member_favorites", "orders",
                    "member_coupon_usage"),
            List.of("order_items", "order_status_histories"));

    private static final List<String> REGISTRATION_ORDER = PHASES.stream()
            .flatMap(List::stream)
            .toList();

    /*
     * Parent-child edges taken from sql/db2/schema/01_masters.sql through
     * 07_other_business.sql. Duplicate references between the same tables are
     * represented by one graph edge.
     */
    private static final List<Dependency> DDL_DEPENDENCIES = List.of(
            new Dependency("members", "inquiries"),
            new Dependency("members", "member_additional_addresses"),
            new Dependency("members", "product_review"),
            new Dependency("members", "member_favorites"),
            new Dependency("members", "orders"),
            new Dependency("products", "product_review"),
            new Dependency("products", "member_favorites"),
            new Dependency("products", "product_variants"),
            new Dependency("colors", "product_variants"),
            new Dependency("products", "product_desk_attributes"),
            new Dependency("desk_top_shapes", "product_desk_attributes"),
            new Dependency("desk_tastes", "product_desk_attributes"),
            new Dependency("products", "product_chair_attributes"),
            new Dependency("chair_functions", "product_chair_attributes"),
            new Dependency("chair_materials", "product_chair_attributes"),
            new Dependency("chair_tastes", "product_chair_attributes"),
            new Dependency("products", "product_storage_attributes"),
            new Dependency("storage_usages", "product_storage_attributes"),
            new Dependency("storage_tastes", "product_storage_attributes"),
            new Dependency("coupons", "member_coupon_usage"),
            new Dependency("orders", "order_items"),
            new Dependency("orders", "order_status_histories"),
            new Dependency("products", "popular_product_rankings"),
            new Dependency("products", "recommended_related_products"));

    private final JdbcTemplate jdbcTemplate;
    private final Path insertSqlDirectory;
    private final String targetSchema;
    private final String datasourceUrl;
    private final int jdbcBatchSize;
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
            @Value("${app.migration.target-schema:DB2INST1}") String targetSchema,
            @Value("${app.migration.jdbc-batch-size:200}") int jdbcBatchSize) {
        this(new JdbcTemplate(dataSource), Path.of(insertSqlDirectory),
                targetSchema, jdbcBatchSize, datasourceUrl);
    }

    Db2BatchWriter(JdbcTemplate jdbcTemplate, Path insertSqlDirectory,
            String targetSchema, int jdbcBatchSize) {
        this(jdbcTemplate, insertSqlDirectory, targetSchema, jdbcBatchSize, "jdbc:db2:");
    }

    private Db2BatchWriter(JdbcTemplate jdbcTemplate, Path insertSqlDirectory,
            String targetSchema, int jdbcBatchSize, String datasourceUrl) {
        if (jdbcTemplate == null || insertSqlDirectory == null) {
            throw new IllegalArgumentException("JDBC template and INSERT directory are required");
        }
        if (targetSchema == null || !SAFE_SCHEMA.matcher(targetSchema).matches()) {
            throw new IllegalArgumentException("Invalid Db2 schema identifier");
        }
        if (jdbcBatchSize < 1) {
            throw new IllegalArgumentException("JDBC batch size must be at least one");
        }

        validateRegistrationOrder(REGISTRATION_ORDER);
        this.jdbcTemplate = jdbcTemplate;
        this.insertSqlDirectory = insertSqlDirectory;
        this.targetSchema = targetSchema.toUpperCase(Locale.ROOT);
        this.datasourceUrl = datasourceUrl;
        this.jdbcBatchSize = jdbcBatchSize;
    }

    /**
     * Returns the fixed business-table order. Spring Batch Job configuration must
     * create one sequential Step per table using this list.
     */
    public static List<String> registrationOrder() {
        return REGISTRATION_ORDER;
    }

    public static List<List<String>> phases() {
        return PHASES;
    }

    static List<Dependency> ddlDependencies() {
        return DDL_DEPENDENCIES;
    }

    /**
     * Validates the exact confirmed plan and its DDL-derived dependency graph.
     * Batch metadata tables are intentionally excluded.
     */
    public static void validateRegistrationOrder(List<String> order) {
        validateDependencies(order, DDL_DEPENDENCIES);
        if (!REGISTRATION_ORDER.equals(order)) {
            throw new IllegalArgumentException("Migration table order differs from the confirmed three-phase order");
        }

        Set<String> configured = new HashSet<>(order);
        Set<String> definedBusinessTables = new HashSet<>(CsvDb2TableColumns.tableNames());
        definedBusinessTables.retainAll(configured);
        if (definedBusinessTables.size() != 28 || !definedBusinessTables.equals(configured)) {
            throw new IllegalStateException("The business-table plan does not match CsvDb2TableColumns");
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
        if (!tables.equals(new HashSet<>(REGISTRATION_ORDER))) {
            throw new IllegalArgumentException("Migration order has missing or unexpected tables");
        }

        Map<String, Integer> positions = new HashMap<>();
        Map<String, Set<String>> children = new HashMap<>();
        Map<String, Integer> indegree = new HashMap<>();
        for (String table : normalizedOrder) {
            positions.put(table, positions.size());
            children.put(table, new HashSet<>());
            indegree.put(table, 0);
        }

        for (Dependency dependency : dependencies) {
            String parent = normalizeTable(dependency.parent());
            String child = normalizeTable(dependency.child());
            if (!tables.contains(parent) || !tables.contains(child)) {
                throw new IllegalArgumentException("Dependency references a table outside the business migration plan");
            }
            if (parent.equals(child)) {
                throw new IllegalArgumentException("A table cannot depend on itself: " + parent);
            }
            if (children.get(parent).add(child)) {
                indegree.compute(child, (ignored, value) -> value + 1);
            }
        }

        ArrayDeque<String> ready = new ArrayDeque<>();
        indegree.forEach((table, degree) -> {
            if (degree == 0) {
                ready.add(table);
            }
        });
        int visited = 0;
        while (!ready.isEmpty()) {
            String parent = ready.removeFirst();
            visited++;
            for (String child : children.get(parent)) {
                int remaining = indegree.compute(child, (ignored, value) -> value - 1);
                if (remaining == 0) {
                    ready.addLast(child);
                }
            }
        }
        if (visited != tables.size()) {
            throw new IllegalArgumentException("DDL dependency graph contains a cycle");
        }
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
        String csvFile = rows.get(0).csvFileName();
        for (Row row : rows) {
            if (!table.equals(normalizeTable(row.tableName())) || !csvFile.equals(row.csvFileName())) {
                throw new IllegalArgumentException("A chunk must contain rows from one table and one CSV file");
            }
        }
        if (!REGISTRATION_ORDER.contains(table)) {
            throw new IllegalArgumentException("Table is not a business migration target: " + table);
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
                    // Every row submitted to executeBatch() in a rolled-back chunk failed to persist.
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

    /** Returns row counts observed by this writer instance; they are not restart-persistent. */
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
        Path sqlPath = insertSqlDirectory.resolve(table + ".sql");
        final String template;
        try {
            template = Files.readString(sqlPath, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read INSERT template for " + table + " from " + sqlPath, ex);
        }

        Matcher matcher = INSERT_TEMPLATE.matcher(template);
        if (!matcher.find()) {
            throw new IllegalStateException("Invalid INSERT template for " + table);
        }
        String templateTable = matcher.group(1).toLowerCase(Locale.ROOT);
        if (!table.equals(templateTable)) {
            throw new IllegalStateException("INSERT template table does not match " + table);
        }

        List<String> sqlColumns = splitColumns(matcher.group(2));
        List<String> configuredColumns = CsvDb2TableColumns.forTable(table).stream()
                .map(column -> column.name().toUpperCase(Locale.ROOT))
                .toList();
        if (!sqlColumns.equals(configuredColumns)) {
            throw new IllegalStateException("INSERT template columns do not match CsvDb2TableColumns for " + table);
        }

        long placeholders = matcher.group(3).chars().filter(character -> character == '?').count();
        if (placeholders != configuredColumns.size()) {
            throw new IllegalStateException("INSERT placeholder count does not match columns for " + table);
        }
        return template.replace("<TARGET_SCHEMA>", targetSchema);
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
            if (updateCount <= 0) {
                throw new InvalidBatchUpdateCountsException(updateCounts,
                        "Db2 returned a non-success JDBC batch update count");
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
                ? error.getClass().getSimpleName() : sqlException.getClass().getSimpleName();
        log.error("Db2 INSERT failed: table={}, csv={}, records={}, SQLState={}, errorCode={}, exceptionType={}, reason={}",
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
                ? sqlState : "unknown";
    }

    String safeMessage(Throwable ignored) {
        return "CSV値を定義済みのDb2型へ変換できませんでした";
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

    /**
     * Per-writer observed counts. Read/conversion counts describe processing attempts;
     * Db2 successes and failures are finalized only after chunk transaction completion.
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
