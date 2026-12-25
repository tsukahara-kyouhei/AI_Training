package jp.co.skig.officeorder.migration.jdbc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.BatchUpdateException;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import jp.co.skig.officeorder.migration.transform.CsvDb2TableColumns;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class Db2BatchWriterTest {

        @TempDir
        Path tempDir;

        @AfterEach
        void clearTransactionSynchronization() {
                if (TransactionSynchronizationManager.isSynchronizationActive()) {
                        TransactionSynchronizationManager.clearSynchronization();
                }
                TransactionSynchronizationManager.setActualTransactionActive(false);
        }

        @Test
        void registrationOrderIsDdlDerivedDeterministicAndIncludesEveryMigrationTable() {
                List<Db2BatchWriter.ForeignKey> foreignKeys = Db2BatchWriter
                                .ddlForeignKeys(Path.of("sql", "db2", "schema"));
                List<String> order = Db2BatchWriter.registrationOrder();
                List<String> repeatedOrder = Db2BatchWriter.registrationOrder();

                assertEquals(34, order.size());
                assertEquals(34, Set.copyOf(order).size());
                assertEquals(CsvDb2TableColumns.tableNames(), Set.copyOf(order));
                assertTrue(order.containsAll(Set.of(
                                "batch_job_execution",
                                "batch_job_execution_context",
                                "batch_job_execution_params",
                                "batch_job_instance",
                                "batch_step_execution",
                                "batch_step_execution_context")));
                assertEquals(order, repeatedOrder);
                for (Db2BatchWriter.ForeignKey foreignKey : foreignKeys) {
                        assertTrue(order.indexOf(foreignKey.parentTable()) < order.indexOf(foreignKey.childTable()),
                                        () -> "Parent must precede child for " + foreignKey);
                }
                Db2BatchWriter.validateRegistrationOrder(order);
        }

        @Test
        void ddlDependencyEdgesMatchMigrationForeignKeysAndDetectCyclesAndBadOrder() {
                List<Db2BatchWriter.ForeignKey> actualForeignKeys = Db2BatchWriter
                                .ddlForeignKeys(Path.of("sql", "db2", "schema"));
                Set<Db2BatchWriter.Dependency> expectedDependencies = expectedMigrationDependencies();
                assertEquals(30, actualForeignKeys.size());
                assertEquals(expectedMigrationForeignKeys(), Set.copyOf(actualForeignKeys));
                assertEquals(Map.ofEntries(
                                Map.entry("batch_job_execution", 1L),
                                Map.entry("batch_job_execution_context", 1L),
                                Map.entry("batch_job_execution_params", 1L),
                                Map.entry("batch_step_execution", 1L),
                                Map.entry("batch_step_execution_context", 1L),
                                Map.entry("inquiries", 1L),
                                Map.entry("member_additional_addresses", 1L),
                                Map.entry("member_coupon_usage", 1L),
                                Map.entry("member_favorites", 2L),
                                Map.entry("order_items", 1L),
                                Map.entry("order_status_histories", 1L),
                                Map.entry("orders", 1L),
                                Map.entry("popular_product_rankings", 1L),
                                Map.entry("product_chair_attributes", 4L),
                                Map.entry("product_desk_attributes", 3L),
                                Map.entry("product_review", 2L),
                                Map.entry("product_storage_attributes", 3L),
                                Map.entry("product_variants", 2L),
                                Map.entry("recommended_related_products", 2L)),

                                actualForeignKeys.stream().collect(java.util.stream.Collectors.groupingBy(
                                                Db2BatchWriter.ForeignKey::childTable,
                                                java.util.stream.Collectors.counting())));
                assertEquals(expectedDependencies, Set.copyOf(Db2BatchWriter.ddlDependencies()));

                List<Db2BatchWriter.Dependency> cycle = new ArrayList<>(expectedDependencies);
                cycle.add(new Db2BatchWriter.Dependency("orders", "members"));
                IllegalArgumentException cycleException = assertThrows(IllegalArgumentException.class,
                                () -> Db2BatchWriter.validateDependencies(Db2BatchWriter.registrationOrder(), cycle));
                assertTrue(cycleException.getMessage().contains("cycle"));
                assertTrue(cycleException.getMessage().contains("members"));
                assertTrue(cycleException.getMessage().contains("orders"));

                List<Db2BatchWriter.Dependency> reversed = List.of(
                                new Db2BatchWriter.Dependency("members", "announcements"));
                IllegalArgumentException orderException = assertThrows(IllegalArgumentException.class,
                                () -> Db2BatchWriter.validateDependencies(Db2BatchWriter.registrationOrder(),
                                                reversed));
                assertTrue(orderException.getMessage().contains("precede"));
        }

        @Test
        void ddlParserPreservesAlterTableCompositeKeysAndIgnoresCommentsAndStrings() throws Exception {
                Path ddlDirectory = createDdlFixture("""
                                /* REFERENCES block_fake (id) */
                                ALTER TABLE ORDERS
                                    ADD CONSTRAINT fk_orders_members
                                    FOREIGN KEY (member_id, other_id)
                                    REFERENCES DB2INST1.MEMBERS (id, other_id);
                                -- ALTER TABLE ORDERS ADD FOREIGN KEY (id) REFERENCES line_fake (id)
                                """);

                List<Db2BatchWriter.ForeignKey> foreignKeys = Db2BatchWriter.ddlForeignKeys(ddlDirectory);

                assertEquals(List.of(new Db2BatchWriter.ForeignKey(
                                "orders", "members", List.of("member_id", "other_id"), List.of("id", "other_id"))),
                                foreignKeys);
        }

        @Test
        void rejectsForeignKeysQualifiedByAnotherSchema() throws Exception {
                Path ddlDirectory = createDdlFixture("""
                                ALTER TABLE orders
                                    ADD CONSTRAINT fk_orders_members
                                    FOREIGN KEY (member_id)
                                    REFERENCES OTHER_SCHEMA.members (id);
                                """);

                IllegalStateException exception = assertThrows(IllegalStateException.class,
                                () -> Db2BatchWriter.ddlForeignKeys(ddlDirectory));

                assertTrue(exception.getMessage().contains("target schema"));
        }

        @Test
        void commitsSuccessfulRowsOnlyAfterTransactionCompletion() throws Exception {
                WriterFixture fixture = createFixture(new int[] { 1 });
                beginTransaction();

                fixture.writer().write(Chunk.of(row(1)));
                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                verify(fixture.statement()).setNull(1, Types.BIGINT);
                verify(fixture.statement()).addBatch();
                verify(fixture.statement()).executeBatch();

                completeTransaction(TransactionSynchronization.STATUS_COMMITTED);
                assertEquals(1, fixture.writer().counts().csvReadCount());
                assertEquals(1, fixture.writer().counts().conversionSuccessCount());
                assertEquals(1, fixture.writer().counts().db2SuccessCount());
                assertEquals(0, fixture.writer().counts().db2FailureCount());
        }

        @Test
        void acceptsSuccessNoInfoAndCountsCommittedRows() throws Exception {
                WriterFixture fixture = createFixture(new int[] { Statement.SUCCESS_NO_INFO });
                beginTransaction();

                fixture.writer().write(Chunk.of(row(1)));
                completeTransaction(TransactionSynchronization.STATUS_COMMITTED);

                assertEquals(1, fixture.writer().counts().db2SuccessCount());
        }

        @Test
        void rollbackDoesNotCountExecutedRowsAsSuccessful() throws Exception {
                WriterFixture fixture = createFixture(new int[] { 1 });
                beginTransaction();

                fixture.writer().write(Chunk.of(row(1)));
                completeTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                assertEquals(1, fixture.writer().counts().db2FailureCount());
        }

        @Test
        void invalidUpdateCountsFailWriterAndAreCountedAsRolledBackAttempts() throws Exception {
                WriterFixture fixture = createFixture(new int[] { 0 });
                beginTransaction();

                assertThrows(Db2BatchWriter.Db2BatchWriteException.class,
                                () -> fixture.writer().write(Chunk.of(row(1))));
                completeTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                assertEquals(1, fixture.writer().counts().db2FailureCount());
        }

        @Test
        void validatesInsertUpdateCountValues() throws Exception {
                Db2BatchWriter writer = new Db2BatchWriter(
                                mock(JdbcTemplate.class), tempDir, "DB2INST1", 10);

                writer.validateUpdateCounts(new int[] { 1, Statement.SUCCESS_NO_INFO }, 2);
                assertThrows(IllegalStateException.class,
                                () -> writer.validateUpdateCounts(new int[] { Statement.EXECUTE_FAILED }, 1));
                assertThrows(IllegalStateException.class, () -> writer.validateUpdateCounts(new int[] { 0 }, 1));
                assertThrows(IllegalStateException.class, () -> writer.validateUpdateCounts(new int[] { -4 }, 1));
                assertThrows(IllegalStateException.class, () -> writer.validateUpdateCounts(new int[] { 2 }, 1));
                assertThrows(IllegalStateException.class, () -> writer.validateUpdateCounts(null, 1));
                assertThrows(IllegalStateException.class, () -> writer.validateUpdateCounts(new int[] { 1 }, 2));
        }

        @Test
        void conversionFailureIsNotCountedAsDb2RegistrationFailure() throws Exception {
                WriterFixture fixture = createFixture(new int[] { 1 });
                List<String> invalidFields = new ArrayList<>(Collections.nCopies(9, "\\N"));
                invalidFields.set(0, "not-a-number");
                Db2BatchWriter.Row invalidRow = new Db2BatchWriter.Row(
                                "announcements", "announcements.csv", 1, invalidFields,
                                Collections.nCopies(9, false));
                beginTransaction();

                assertThrows(IllegalArgumentException.class,
                                () -> fixture.writer().write(Chunk.of(invalidRow)));
                completeTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

                assertEquals(1, fixture.writer().counts().csvReadCount());
                assertEquals(0, fixture.writer().counts().conversionSuccessCount());
                assertEquals(1, fixture.writer().counts().conversionFailureCount());
                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                assertEquals(0, fixture.writer().counts().db2FailureCount());
                verifyNoMoreInteractions(fixture.statement());
        }

        @Test
        void batchExceptionUsesNestedCauseAndOnlyMapsCompleteUpdateCountArrays() throws Exception {
                WriterFixture fixture = createFixture(new int[] { 1 });
                Db2BatchWriter.Row second = row(2);
                List<Db2BatchWriter.Row> records = List.of(row(1), second);
                BatchUpdateException fullCounts = new BatchUpdateException(
                                "sensitive value", "23505", 1,
                                new int[] { 1, Statement.EXECUTE_FAILED });
                BatchUpdateException partialCounts = new BatchUpdateException(
                                "sensitive value", "23505", 1, new int[] { 1 });
                DataAccessResourceFailureException wrapped = new DataAccessResourceFailureException(
                                "message may contain private data", new SQLException("outer", fullCounts));

                assertEquals("2", fixture.writer().failedRecordRange(records, fullCounts));
                assertEquals("失敗レコード特定不可", fixture.writer().failedRecordRange(records, partialCounts));
                assertEquals(fullCounts, fixture.writer().findBatchUpdateException(wrapped));
                assertEquals("CSV値を定義済みのDb2型へ変換できませんでした",
                                fixture.writer().safeMessage(new IllegalArgumentException("private value")));
        }

        @Test
        void jdbcBatchExceptionCountsAllSubmittedRowsAsFailedAfterRollback() throws Exception {
                PreparedStatement statement = mock(PreparedStatement.class);
                BatchUpdateException batchException = new BatchUpdateException(
                                "private value", "23505", 1, new int[] { 1, Statement.EXECUTE_FAILED });
                when(statement.executeBatch()).thenThrow(batchException);
                WriterFixture fixture = createFixture(statement, 10);
                beginTransaction();

                Db2BatchWriter.Db2BatchWriteException failure = assertThrows(
                                Db2BatchWriter.Db2BatchWriteException.class,
                                () -> fixture.writer().write(Chunk.of(row(1), row(2))));
                completeTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

                assertEquals("23505", failure.sqlState());
                assertEquals(1, failure.errorCode());
                assertEquals(BatchUpdateException.class.getName(), failure.databaseExceptionType());
                assertNull(failure.getCause());
                assertFalse(failure.getMessage().contains("private value"));
                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                assertEquals(2, fixture.writer().counts().db2FailureCount());
        }

        @Test
        void rejectsWriterCallsOutsideSpringTransaction() {
                Db2BatchWriter writer = new Db2BatchWriter(mock(JdbcTemplate.class), tempDir, "DB2INST1", 10);

                assertThrows(IllegalStateException.class, () -> writer.write(Chunk.of(row(1))));
        }

        @Test
        void validatesCsvHeadersAndOrderAgainstTableColumns() {
                List<String> headers = CsvDb2TableColumns.forTable("announcements").stream()
                                .map(column -> column.name())
                                .toList();
                Db2BatchWriter.validateCsvHeaders("announcements", headers);

                List<String> reversed = new ArrayList<>(headers);
                Collections.reverse(reversed);
                assertThrows(IllegalArgumentException.class,
                                () -> Db2BatchWriter.validateCsvHeaders("announcements", reversed));
        }

        @Test
        void validatesAllBusinessInsertTemplatesAndRejectsMismatchedColumns() throws Exception {
                Path insertDirectory = Path.of("sql", "db2", "migration", "load", "jdbc", "insert");
                Db2BatchWriter writer = new Db2BatchWriter(
                                mock(JdbcTemplate.class), insertDirectory, "DB2INST1", 10);

                for (String table : Db2BatchWriter.registrationOrder()) {
                        String sql = writer.loadAndValidateInsert(table);
                        assertTrue(sql.contains("INSERT INTO DB2INST1." + table.toUpperCase(java.util.Locale.ROOT)));
                        assertFalse(sql.stripTrailing().endsWith(";"), "JDBC SQL must not include a CLP terminator: " + table);
                        assertEquals(CsvDb2TableColumns.forTable(table).size(), sql.chars().filter(character -> character == '?').count(),
                                "parameter marker count must match configured columns: " + table);
                }

                List<String> columns = CsvDb2TableColumns.forTable("announcements").stream()
                                .map(column -> column.name().toUpperCase(java.util.Locale.ROOT))
                                .toList();
                String valid = insertSql("<TARGET_SCHEMA>", "ANNOUNCEMENTS", columns,
                                Collections.nCopies(columns.size(), "?"));
                assertInvalidTemplate(valid + "\nDELETE FROM DB2INST1.ANNOUNCEMENTS;");
                assertInvalidTemplate(
                                valid + "\nINSERT INTO <TARGET_SCHEMA>.ANNOUNCEMENTS (ANNOUNCEMENT_ID) VALUES (?);");
                assertInvalidTemplate(insertSql("<TARGET_SCHEMA>", "PRODUCTS", columns,
                                Collections.nCopies(columns.size(), "?")));
                assertInvalidTemplate(insertSql("OTHER_SCHEMA", "ANNOUNCEMENTS", columns,
                                Collections.nCopies(columns.size(), "?")));
                assertInvalidTemplate(insertSql("<TARGET_SCHEMA>", "ANNOUNCEMENTS",
                                List.of("TITLE", "ANNOUNCEMENT_ID"), List.of("?", "?")));
                List<String> reversed = new ArrayList<>(columns);
                Collections.reverse(reversed);
                assertInvalidTemplate(insertSql("<TARGET_SCHEMA>", "ANNOUNCEMENTS", reversed,
                                Collections.nCopies(columns.size(), "?")));
                assertInvalidTemplate(insertSql("<TARGET_SCHEMA>", "ANNOUNCEMENTS", columns,
                                Collections.nCopies(columns.size() - 1, "?")));
                assertInvalidTemplate(insertSql("<TARGET_SCHEMA>", "ANNOUNCEMENTS", columns,
                                List.of("COALESCE(?)")));
                assertInvalidTemplate("");

                assertThrows(IllegalArgumentException.class,
                                () -> new Db2BatchWriter(mock(JdbcTemplate.class), badDirectory(),
                                                "DB2INST1;DROP", 10));
        }

        @Test
        void doesNotLogUntrustedCsvFileNamesAsSupplied() {
                Db2BatchWriter writer = new Db2BatchWriter(
                                mock(JdbcTemplate.class), tempDir, "DB2INST1", 10);

                assertEquals("announcements.csv",
                                writer.safeCsvFileName("announcements", "announcements.csv"));
                assertEquals("<csv-name-omitted>",
                                writer.safeCsvFileName("announcements", "..\\private" + (char) 10 + "data.csv"));
                assertEquals("<csv-name-omitted>",
                                writer.safeCsvFileName("announcements", "customer-email-list.csv"));
        }

        @Test
        void executesElevenRowsAsTwoBatchesAndRollbackCountsAllSubmittedRowsAsFailed() throws Exception {
                PreparedStatement statement = mock(PreparedStatement.class);
                when(statement.executeBatch()).thenReturn(successCounts(10)).thenThrow(
                                new BatchUpdateException("private", "23505", 1,
                                                new int[] { Statement.EXECUTE_FAILED }));
                WriterFixture fixture = createFixture(statement, 10);
                beginTransaction();

                assertThrows(Db2BatchWriter.Db2BatchWriteException.class,
                                () -> fixture.writer().write(Chunk.of(rows(1, 11).toArray(Db2BatchWriter.Row[]::new))));

                verify(statement, org.mockito.Mockito.times(2)).executeBatch();
                completeTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);
                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                assertEquals(11, fixture.writer().counts().db2FailureCount());
        }

        @Test
        void rollbackAfterBothElevenRowBatchesNeverCountsSuccessfulExecutionsAsCommitted() throws Exception {
                PreparedStatement statement = mock(PreparedStatement.class);
                when(statement.executeBatch()).thenReturn(successCounts(10), successCounts(1));
                WriterFixture fixture = createFixture(statement, 10);
                beginTransaction();

                fixture.writer().write(Chunk.of(rows(1, 11).toArray(Db2BatchWriter.Row[]::new)));
                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                verify(statement, org.mockito.Mockito.times(2)).executeBatch();
                completeTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                assertEquals(11, fixture.writer().counts().db2FailureCount());
        }

        @Test
        void secondBatchConversionFailureRollsBackFirstBatchWithoutCountingConversionAsDbFailure()
                        throws Exception {
                PreparedStatement statement = mock(PreparedStatement.class);
                when(statement.executeBatch()).thenReturn(successCounts(10));
                WriterFixture fixture = createFixture(statement, 10);
                List<Db2BatchWriter.Row> rows = rows(1, 11);
                List<String> invalidFields = new ArrayList<>(Collections.nCopies(9, "\\N"));
                invalidFields.set(0, "not-a-number");
                rows.set(10, new Db2BatchWriter.Row(
                                "announcements", "announcements.csv", 11, invalidFields,
                                Collections.nCopies(9, false)));
                beginTransaction();

                assertThrows(IllegalArgumentException.class,
                                () -> fixture.writer().write(Chunk.of(rows.toArray(Db2BatchWriter.Row[]::new))));

                verify(statement).executeBatch();
                completeTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);
                assertEquals(10, fixture.writer().counts().conversionSuccessCount());
                assertEquals(1, fixture.writer().counts().conversionFailureCount());
                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                assertEquals(10, fixture.writer().counts().db2FailureCount());
        }

        @Test
        void multipleWriteCallsInOneTransactionAreCountedOnceAfterCommit() throws Exception {
                PreparedStatement statement = mock(PreparedStatement.class);
                when(statement.executeBatch()).thenReturn(new int[] { 1 }, new int[] { 1 });
                WriterFixture fixture = createFixture(statement, 10);
                beginTransaction();

                fixture.writer().write(Chunk.of(row(1)));
                fixture.writer().write(Chunk.of(row(2)));
                assertEquals(0, fixture.writer().counts().db2SuccessCount());
                completeTransaction(TransactionSynchronization.STATUS_COMMITTED);

                assertEquals(2, fixture.writer().counts().db2SuccessCount());
                assertEquals(0, fixture.writer().counts().db2FailureCount());
        }

        @Test
        void springDataSourceTransactionCommitsAndRollsBackJdbcTemplateWrites() throws Exception {
                DataSource dataSource = mock(DataSource.class);
                Connection connection = mock(Connection.class);
                PreparedStatement statement = mock(PreparedStatement.class);
                when(dataSource.getConnection()).thenReturn(connection);
                when(connection.getAutoCommit()).thenReturn(true);
                when(connection.prepareStatement(anyString())).thenReturn(statement);
                when(statement.executeBatch()).thenReturn(new int[] { 1 }, new int[] { 1 });

                Path sqlDirectory = tempDir.resolve("spring-transaction-inserts");
                Files.createDirectories(sqlDirectory);
                List<String> columns = CsvDb2TableColumns.forTable("announcements").stream()
                                .map(column -> column.name().toUpperCase(java.util.Locale.ROOT))
                                .toList();
                Files.writeString(sqlDirectory.resolve("announcements.sql"),
                                insertSql("<TARGET_SCHEMA>", "ANNOUNCEMENTS", columns,
                                                Collections.nCopies(columns.size(), "?")));
                Db2BatchWriter writer = new Db2BatchWriter(
                                new JdbcTemplate(dataSource), sqlDirectory, "DB2INST1", 10);
                TransactionTemplate transactions = new TransactionTemplate(
                                new DataSourceTransactionManager(dataSource));

                transactions.executeWithoutResult(status -> {
                        writer.write(Chunk.of(row(1)));
                        assertEquals(0, writer.counts().db2SuccessCount());
                });
                transactions.executeWithoutResult(status -> {
                        writer.write(Chunk.of(row(2)));
                        status.setRollbackOnly();
                });

                assertEquals(1, writer.counts().db2SuccessCount());
                assertEquals(1, writer.counts().db2FailureCount());
                verify(connection).commit();
                verify(connection).rollback();
        }

        @Test
        void stripsLineAndBlockCommentsBeforeValidatedInsertSql() throws Exception {
                List<String> columns = CsvDb2TableColumns.forTable("announcements").stream()
                                .map(column -> column.name().toUpperCase(java.util.Locale.ROOT))
                                .toList();
                String valid = insertSql("<TARGET_SCHEMA>", "ANNOUNCEMENTS", columns,
                                Collections.nCopies(columns.size(), "?"));
                Path directory = tempDir.resolve("commented-insert");
                Files.createDirectories(directory);
                Files.writeString(directory.resolve("announcements.sql"),
                                "-- CRLF comment\r\n/* block\r\ncomment */\r\n" + valid);

                Db2BatchWriter writer = new Db2BatchWriter(mock(JdbcTemplate.class), directory, "DB2INST1", 10);

                assertTrue(writer.loadAndValidateInsert("announcements").startsWith("INSERT INTO DB2INST1."));
        }

        private WriterFixture createFixture(int[] updateCounts) throws Exception {
                PreparedStatement statement = mock(PreparedStatement.class);
                when(statement.executeBatch()).thenReturn(updateCounts);
                return createFixture(statement);
        }

        private WriterFixture createFixture(PreparedStatement statement) throws Exception {
                return createFixture(statement, 10);
        }

        private WriterFixture createFixture(PreparedStatement statement, int batchSize) throws Exception {
                JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
                doAnswer(invocation -> {
                        PreparedStatementCallback<int[]> callback = invocation.getArgument(1);
                        try {
                                return callback.doInPreparedStatement(statement);
                        } catch (SQLException exception) {
                                throw new DataAccessResourceFailureException(
                                                "private exception message",
                                                new SQLException("outer exception", exception));
                        }
                }).when(jdbcTemplate).execute(anyString(),
                                org.mockito.ArgumentMatchers.<PreparedStatementCallback<int[]>>any());

                Path sqlDirectory = tempDir.resolve("insert-" + System.nanoTime());
                Files.createDirectories(sqlDirectory);
                List<String> columns = CsvDb2TableColumns.forTable("announcements").stream()
                                .map(column -> column.name().toUpperCase(java.util.Locale.ROOT))
                                .toList();
                String placeholders = String.join(", ", Collections.nCopies(columns.size(), "?"));
                Files.writeString(sqlDirectory.resolve("announcements.sql"),
                                insertSql("<TARGET_SCHEMA>", "ANNOUNCEMENTS", columns,
                                                Collections.nCopies(columns.size(), "?")));
                return new WriterFixture(new Db2BatchWriter(
                                jdbcTemplate, sqlDirectory, "DB2INST1", batchSize), statement);
        }

        private List<Db2BatchWriter.Row> rows(long firstRecord, int count) {
                return IntStream.range(0, count)
                                .mapToObj(index -> row(firstRecord + index))
                                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        }

        private String insertSql(String schema, String table, List<String> columns, List<String> values) {
                return "INSERT INTO " + schema + "." + table + " ("
                                + String.join(", ", columns) + ") VALUES ("
                                + String.join(", ", values) + ");";
        }

        private int[] successCounts(int count) {
                int[] counts = new int[count];
                java.util.Arrays.fill(counts, 1);
                return counts;
        }

        private void assertInvalidTemplate(String template) throws Exception {
                Path badDirectory = tempDir.resolve("bad-insert-" + System.nanoTime());
                Files.createDirectories(badDirectory);
                Files.writeString(badDirectory.resolve("announcements.sql"), template);
                Db2BatchWriter writer = new Db2BatchWriter(
                                mock(JdbcTemplate.class), badDirectory, "DB2INST1", 10);
                assertThrows(IllegalStateException.class, () -> writer.loadAndValidateInsert("announcements"));
        }

        private Path badDirectory() throws Exception {
                Path directory = tempDir.resolve("schema-validation-" + System.nanoTime());
                Files.createDirectories(directory);
                return directory;
        }

        private Set<Db2BatchWriter.Dependency> expectedBusinessDependencies() {
                return Set.of(
                                new Db2BatchWriter.Dependency("members", "inquiries"),
                                new Db2BatchWriter.Dependency("members", "member_additional_addresses"),
                                new Db2BatchWriter.Dependency("members", "product_review"),
                                new Db2BatchWriter.Dependency("members", "member_favorites"),
                                new Db2BatchWriter.Dependency("members", "orders"),
                                new Db2BatchWriter.Dependency("products", "product_review"),
                                new Db2BatchWriter.Dependency("products", "member_favorites"),
                                new Db2BatchWriter.Dependency("products", "product_variants"),
                                new Db2BatchWriter.Dependency("colors", "product_variants"),
                                new Db2BatchWriter.Dependency("products", "product_desk_attributes"),
                                new Db2BatchWriter.Dependency("desk_top_shapes", "product_desk_attributes"),
                                new Db2BatchWriter.Dependency("desk_tastes", "product_desk_attributes"),
                                new Db2BatchWriter.Dependency("products", "product_chair_attributes"),
                                new Db2BatchWriter.Dependency("chair_functions", "product_chair_attributes"),
                                new Db2BatchWriter.Dependency("chair_materials", "product_chair_attributes"),
                                new Db2BatchWriter.Dependency("chair_tastes", "product_chair_attributes"),
                                new Db2BatchWriter.Dependency("products", "product_storage_attributes"),
                                new Db2BatchWriter.Dependency("storage_usages", "product_storage_attributes"),
                                new Db2BatchWriter.Dependency("storage_tastes", "product_storage_attributes"),
                                new Db2BatchWriter.Dependency("coupons", "member_coupon_usage"),
                                new Db2BatchWriter.Dependency("orders", "order_items"),
                                new Db2BatchWriter.Dependency("orders", "order_status_histories"),
                                new Db2BatchWriter.Dependency("products", "popular_product_rankings"),
                                new Db2BatchWriter.Dependency("products", "recommended_related_products"));
        }

        private Set<Db2BatchWriter.Dependency> expectedMigrationDependencies() {
                Set<Db2BatchWriter.Dependency> expected = new HashSet<>(expectedBusinessDependencies());

                expected.addAll(Set.of(
                                new Db2BatchWriter.Dependency(
                                                "batch_job_instance",
                                                "batch_job_execution"),
                                new Db2BatchWriter.Dependency(
                                                "batch_job_execution",
                                                "batch_job_execution_params"),
                                new Db2BatchWriter.Dependency(
                                                "batch_job_execution",
                                                "batch_step_execution"),
                                new Db2BatchWriter.Dependency(
                                                "batch_step_execution",
                                                "batch_step_execution_context"),
                                new Db2BatchWriter.Dependency(
                                                "batch_job_execution",
                                                "batch_job_execution_context")));

                return Set.copyOf(expected);
        }

        private Set<Db2BatchWriter.ForeignKey> expectedBusinessForeignKeys() {
                return Set.of(
                                foreignKey("product_variants", "product_id", "products", "product_id"),
                                foreignKey("product_variants", "color_id", "colors", "color_id"),
                                foreignKey("product_desk_attributes", "product_id", "products", "product_id"),
                                foreignKey("product_desk_attributes", "top_shape_id", "desk_top_shapes",
                                                "top_shape_id"),
                                foreignKey("product_desk_attributes", "taste_id", "desk_tastes", "taste_id"),
                                foreignKey("product_chair_attributes", "product_id", "products", "product_id"),
                                foreignKey("product_chair_attributes", "function_id", "chair_functions", "function_id"),
                                foreignKey("product_chair_attributes", "material_id", "chair_materials", "material_id"),
                                foreignKey("product_chair_attributes", "taste_id", "chair_tastes", "taste_id"),
                                foreignKey("product_storage_attributes", "product_id", "products", "product_id"),
                                foreignKey("product_storage_attributes", "usage_id", "storage_usages", "usage_id"),
                                foreignKey("product_storage_attributes", "taste_id", "storage_tastes", "taste_id"),
                                foreignKey("member_additional_addresses", "member_id", "members", "member_id"),
                                foreignKey("product_review", "member_id", "members", "member_id"),
                                foreignKey("product_review", "product_id", "products", "product_id"),
                                foreignKey("inquiries", "member_id", "members", "member_id"),
                                foreignKey("orders", "member_id", "members", "member_id"),
                                foreignKey("order_items", "order_id", "orders", "order_id"),
                                foreignKey("order_status_histories", "order_id", "orders", "order_id"),
                                foreignKey("member_coupon_usage", "coupon_id", "coupons", "coupon_id"),
                                foreignKey("member_favorites", "member_id", "members", "member_id"),
                                foreignKey("member_favorites", "product_id", "products", "product_id"),
                                foreignKey("popular_product_rankings", "product_id", "products", "product_id"),
                                foreignKey("recommended_related_products", "source_product_id", "products",
                                                "product_id"),
                                foreignKey("recommended_related_products", "recommended_product_id", "products",
                                                "product_id"));
        }

        private Set<Db2BatchWriter.ForeignKey> expectedMigrationForeignKeys() {
                Set<Db2BatchWriter.ForeignKey> expected = new HashSet<>(expectedBusinessForeignKeys());

                expected.addAll(Set.of(
                                foreignKey(
                                                "batch_job_execution",
                                                "job_instance_id",
                                                "batch_job_instance",
                                                "job_instance_id"),
                                foreignKey(
                                                "batch_job_execution_params",
                                                "job_execution_id",
                                                "batch_job_execution",
                                                "job_execution_id"),
                                foreignKey(
                                                "batch_step_execution",
                                                "job_execution_id",
                                                "batch_job_execution",
                                                "job_execution_id"),
                                foreignKey(
                                                "batch_step_execution_context",
                                                "step_execution_id",
                                                "batch_step_execution",
                                                "step_execution_id"),
                                foreignKey(
                                                "batch_job_execution_context",
                                                "job_execution_id",
                                                "batch_job_execution",
                                                "job_execution_id")));

                return Set.copyOf(expected);
        }

        private Db2BatchWriter.ForeignKey foreignKey(
                        String child, String childColumn, String parent, String parentColumn) {
                return new Db2BatchWriter.ForeignKey(
                                child, parent, List.of(childColumn), List.of(parentColumn));
        }

        private Path createDdlFixture(String extraDdl) throws Exception {
                Path ddlDirectory = tempDir.resolve("ddl-fixture-" + System.nanoTime());
                Files.createDirectories(ddlDirectory);
                StringBuilder ddl = new StringBuilder();
                for (String table : CsvDb2TableColumns.tableNames()) {
                        if (table.equals("orders")) {
                                ddl.append("CREATE TABLE orders (id INT, member_id INT, other_id INT, ")
                                                .append("note VARCHAR(100) DEFAULT 'REFERENCES fake_table (id)');\n");
                        } else {
                                ddl.append("CREATE TABLE ").append(table).append(" (id INT);\n");
                        }
                }
                ddl.append(extraDdl);
                Files.writeString(ddlDirectory.resolve("test.sql"), ddl);
                return ddlDirectory;
        }

        private Db2BatchWriter.Row row(long recordNumber) {
                return new Db2BatchWriter.Row("announcements", "announcements.csv", recordNumber,
                                Collections.nCopies(9, "\\N"), Collections.nCopies(9, false));
        }

        private void beginTransaction() {
                TransactionSynchronizationManager.initSynchronization();
                TransactionSynchronizationManager.setActualTransactionActive(true);
        }

        private void completeTransaction(int status) {
                for (TransactionSynchronization synchronization : TransactionSynchronizationManager
                                .getSynchronizations()) {
                        synchronization.afterCompletion(status);
                }
                TransactionSynchronizationManager.clearSynchronization();
                TransactionSynchronizationManager.setActualTransactionActive(false);
        }

        private record WriterFixture(Db2BatchWriter writer, PreparedStatement statement) {
        }
}
