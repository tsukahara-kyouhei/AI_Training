package jp.co.skig.officeorder.migration.jdbc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.BatchUpdateException;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import jp.co.skig.officeorder.migration.transform.CsvDb2TableColumns;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCallback;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
    void registrationOrderMatchesAllThreeConfirmedPhases() {
        List<List<String>> expectedPhases = List.of(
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
        List<String> expectedOrder = expectedPhases.stream().flatMap(List::stream).toList();

        assertEquals(expectedPhases, Db2BatchWriter.phases());
        assertEquals(expectedOrder, Db2BatchWriter.registrationOrder());
        assertEquals(28, expectedOrder.size());
        assertTrue(expectedOrder.stream().noneMatch(table -> table.startsWith("batch_")));
    }

    @Test
    void ddlDependencyEdgesMatchBusinessForeignKeysAndDetectCyclesAndBadOrder() {
        Set<Db2BatchWriter.Dependency> expectedDependencies = Set.of(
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
        assertEquals(expectedDependencies, Set.copyOf(Db2BatchWriter.ddlDependencies()));

        List<Db2BatchWriter.Dependency> cycle = new ArrayList<>(expectedDependencies);
        cycle.add(new Db2BatchWriter.Dependency("orders", "members"));
        IllegalArgumentException cycleException = assertThrows(IllegalArgumentException.class,
                () -> Db2BatchWriter.validateDependencies(Db2BatchWriter.registrationOrder(), cycle));
        assertTrue(cycleException.getMessage().contains("cycle"));

        List<Db2BatchWriter.Dependency> reversed = List.of(
                new Db2BatchWriter.Dependency("members", "announcements"));
        IllegalArgumentException orderException = assertThrows(IllegalArgumentException.class,
                () -> Db2BatchWriter.validateDependencies(Db2BatchWriter.registrationOrder(), reversed));
        assertTrue(orderException.getMessage().contains("precede"));
    }

    @Test
    void commitsSuccessfulRowsOnlyAfterTransactionCompletion() throws Exception {
        WriterFixture fixture = createFixture(new int[] {1});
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
        WriterFixture fixture = createFixture(new int[] {Statement.SUCCESS_NO_INFO});
        beginTransaction();

        fixture.writer().write(Chunk.of(row(1)));
        completeTransaction(TransactionSynchronization.STATUS_COMMITTED);

        assertEquals(1, fixture.writer().counts().db2SuccessCount());
    }

    @Test
    void rollbackDoesNotCountExecutedRowsAsSuccessful() throws Exception {
        WriterFixture fixture = createFixture(new int[] {1});
        beginTransaction();

        fixture.writer().write(Chunk.of(row(1)));
        completeTransaction(TransactionSynchronization.STATUS_ROLLED_BACK);

        assertEquals(0, fixture.writer().counts().db2SuccessCount());
        assertEquals(1, fixture.writer().counts().db2FailureCount());
    }

    @Test
    void invalidUpdateCountsFailWriterAndAreCountedAsRolledBackAttempts() throws Exception {
        WriterFixture fixture = createFixture(new int[] {0});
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

        writer.validateUpdateCounts(new int[] {1, 2, Statement.SUCCESS_NO_INFO}, 3);
        assertThrows(IllegalStateException.class,
                () -> writer.validateUpdateCounts(new int[] {Statement.EXECUTE_FAILED}, 1));
        assertThrows(IllegalStateException.class, () -> writer.validateUpdateCounts(new int[] {0}, 1));
        assertThrows(IllegalStateException.class, () -> writer.validateUpdateCounts(new int[] {-4}, 1));
        assertThrows(IllegalStateException.class, () -> writer.validateUpdateCounts(new int[] {1}, 2));
    }

    @Test
    void conversionFailureIsNotCountedAsDb2RegistrationFailure() throws Exception {
        WriterFixture fixture = createFixture(new int[] {1});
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
        WriterFixture fixture = createFixture(new int[] {1});
        Db2BatchWriter.Row second = row(2);
        List<Db2BatchWriter.Row> records = List.of(row(1), second);
        BatchUpdateException fullCounts = new BatchUpdateException(
                "sensitive value", "23505", 1,
                new int[] {1, Statement.EXECUTE_FAILED});
        BatchUpdateException partialCounts = new BatchUpdateException(
                "sensitive value", "23505", 1, new int[] {1});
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
                "private value", "23505", 1, new int[] {1, Statement.EXECUTE_FAILED});
        when(statement.executeBatch()).thenThrow(batchException);
        WriterFixture fixture = createFixture(statement);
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
        }

        Path badDirectory = tempDir.resolve("bad-insert");
        Files.createDirectories(badDirectory);
        Files.writeString(badDirectory.resolve("announcements.sql"),
                "INSERT INTO <TARGET_SCHEMA>.ANNOUNCEMENTS (TITLE, ANNOUNCEMENT_ID) VALUES (?, ?)");
        Db2BatchWriter mismatchedWriter = new Db2BatchWriter(
                mock(JdbcTemplate.class), badDirectory, "DB2INST1", 10);
        assertThrows(IllegalStateException.class,
                () -> mismatchedWriter.loadAndValidateInsert("announcements"));
    }

    private WriterFixture createFixture(int[] updateCounts) throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeBatch()).thenReturn(updateCounts);
        return createFixture(statement);
    }

    private WriterFixture createFixture(PreparedStatement statement) throws Exception {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        doAnswer(invocation -> {
            PreparedStatementCallback<int[]> callback = invocation.getArgument(1);
            try {
                return callback.doInPreparedStatement(statement);
            } catch (SQLException exception) {
                throw new DataAccessResourceFailureException(
                        "private exception message", new SQLException("outer exception", exception));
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
                "INSERT INTO <TARGET_SCHEMA>.ANNOUNCEMENTS (" + String.join(", ", columns)
                        + ") VALUES (" + placeholders + ");");
        return new WriterFixture(new Db2BatchWriter(
                jdbcTemplate, sqlDirectory, "DB2INST1", 10), statement);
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
        for (TransactionSynchronization synchronization
                : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCompletion(status);
        }
        TransactionSynchronizationManager.clearSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    private record WriterFixture(Db2BatchWriter writer, PreparedStatement statement) {
    }
}
