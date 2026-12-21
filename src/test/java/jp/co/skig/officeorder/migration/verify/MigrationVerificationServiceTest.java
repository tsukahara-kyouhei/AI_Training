package jp.co.skig.officeorder.migration.verify;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MigrationVerificationServiceTest {

    @TempDir
    Path tempDir;

    private MigrationVerificationService service;
    private Connection connection;
    private PreparedStatement countStatement;
    private ResultSet countResultSet;

    @BeforeEach
    void setUp() throws Exception {
        service = new MigrationVerificationService("DB2INST1");
        connection = mock(Connection.class);
        countStatement = mock(PreparedStatement.class);
        countResultSet = mock(ResultSet.class);
        when(connection.prepareStatement(anyString())).thenReturn(countStatement);
        when(countStatement.executeQuery()).thenReturn(countResultSet);
        when(countResultSet.next()).thenReturn(true);
    }

    @Test
    void verifyCountReportsMatchingCsvAndDb2Counts() throws Exception {
        Path csv = writeColorsCsv();
        when(countResultSet.getLong(1)).thenReturn(1L);

        MigrationVerificationService.CountResult result = service.verifyCount(connection, "colors", csv);

        assertEquals(1, result.csvCount());
        assertEquals(1, result.db2Count());
        assertEquals(0, result.difference());
        assertTrue(result.matches());
    }

    @Test
    void selectRowsSqlUsesConfiguredColumnOrderAndValidatesOrderBy() {
        String sql = service.selectRowsSql("colors", List.of("color_id"));

        assertTrue(sql.startsWith("SELECT \"COLOR_ID\", \"COLOR_NAME\", \"COLOR_CODE\""));
        assertTrue(sql.endsWith("FROM \"DB2INST1\".\"COLORS\" ORDER BY \"COLOR_ID\""));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.selectRowsSql("colors", List.of("color_id; DROP TABLE colors")));
    }

    @Test
    void verifyCountReportsNonZeroDifference() throws Exception {
        Path csv = writeColorsCsv();
        when(countResultSet.getLong(1)).thenReturn(3L);

        MigrationVerificationService.CountResult result = service.verifyCount(connection, "colors", csv);

        assertEquals(1, result.csvCount());
        assertEquals(3, result.db2Count());
        assertEquals(2, result.difference());
        assertFalse(result.matches());
    }

    @Test
    void compareRowsReportsTableRecordColumnExpectedAndActualValues() throws Exception {
        Path csv = writeColorsCsv();
        ResultSet db2Rows = mock(ResultSet.class);
        when(db2Rows.next()).thenReturn(true, false);
        when(db2Rows.getObject(anyInt())).thenAnswer(invocation -> switch (invocation.<Integer>getArgument(0)) {
            case 1 -> 1L;
            case 2 -> "別の色";
            case 3 -> "#222222";
            case 4 -> "solid";
            case 5 -> 1;
            case 6 -> true;
            case 7, 8 -> Timestamp.valueOf(LocalDateTime.parse("2026-12-01T10:00:00"));
            default -> throw new IllegalArgumentException("unexpected column index");
        });

        MigrationVerificationService.RowComparison result = service.compareRows("colors", csv, db2Rows);

        assertFalse(result.matches());
        assertEquals(1, result.comparedRows());
        assertEquals(1, result.differingRows());
        assertEquals(1, result.mismatches().size());
        MigrationVerificationService.Mismatch mismatch = result.mismatches().getFirst();
        assertEquals("colors", mismatch.tableName());
        assertEquals(2, mismatch.csvRecordNumber());
        assertEquals("color_name", mismatch.columnName());
        assertEquals("黒", mismatch.expectedValue());
        assertEquals("別の色", mismatch.actualValue());
    }

    @Test
    void combinedReportIncludesCountMismatchInErrorDetails() throws Exception {
        Path csv = writeColorsCsv();
        when(countResultSet.getLong(1)).thenReturn(2L);
        ResultSet db2Rows = mock(ResultSet.class);
        when(db2Rows.next()).thenReturn(true, false);
        when(db2Rows.getObject(anyInt())).thenAnswer(invocation -> switch (invocation.<Integer>getArgument(0)) {
            case 1 -> 1L;
            case 2 -> "黒";
            case 3 -> "#222222";
            case 4 -> "solid";
            case 5 -> 1;
            case 6 -> true;
            case 7, 8 -> Timestamp.valueOf(LocalDateTime.parse("2026-12-01T10:00:00"));
            default -> throw new IllegalArgumentException("unexpected column index");
        });

        MigrationVerificationService.VerificationReport report =
                service.verify("colors", csv, connection, db2Rows);

        assertFalse(report.matches());
        assertEquals(1, report.mismatches().size());
        MigrationVerificationService.Mismatch mismatch = report.mismatches().getFirst();
        assertEquals("$COUNT", mismatch.columnName());
        assertEquals("1", mismatch.expectedValue());
        assertEquals("2", mismatch.actualValue());
    }

    private Path writeColorsCsv() throws Exception {
        Path csv = tempDir.resolve("colors.csv");
        Files.writeString(csv,
                "color_id,color_name,color_code,swatch_type,sort_order,is_active,created_at,updated_at\n"
                        + "1,黒,#222222,solid,1,t,2026-12-01 10:00:00+00,2026-12-01 10:00:00+00\n");
        return csv;
    }
}
