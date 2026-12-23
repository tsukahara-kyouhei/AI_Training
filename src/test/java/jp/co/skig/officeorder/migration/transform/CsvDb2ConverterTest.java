package jp.co.skig.officeorder.migration.transform;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import static jp.co.skig.officeorder.migration.transform.CsvDb2Converter.Column;
import static jp.co.skig.officeorder.migration.transform.CsvDb2Converter.bind;
import static jp.co.skig.officeorder.migration.transform.CsvDb2Converter.bindRow;
import static jp.co.skig.officeorder.migration.transform.CsvDb2Converter.convert;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class CsvDb2ConverterTest {

    @Test
    void nullMarkerUsesSqlNullAndDoesNotCollapseEmptyString() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);
        Column text = Column.varchar("note", 20);

        bind(statement, 1, CsvDb2Converter.NULL_MARKER, text);
        bind(statement, 2, "", text);

        verify(statement).setNull(1, Types.VARCHAR);
        verify(statement).setString(2, "");
        assertNull(convert(CsvDb2Converter.NULL_MARKER, text));
    }

    @Test
    void convertsExactNumbersAndRejectsOverflowOrScaleLoss() {
        assertEquals(9_223_372_036_854_775_807L,
                convert("9223372036854775807", Column.identityBigint("id")));
        assertEquals(new BigDecimal("1234567890.12"),
                convert("1234567890.12", Column.decimal("amount", 12, 2)));
        assertEquals(new BigDecimal("1.20"), convert("1.2", Column.decimal("amount", 4, 2)));

        assertThrows(IllegalArgumentException.class,
                () -> convert("9223372036854775808", Column.bigint("id")));
        assertThrows(IllegalArgumentException.class,
                () -> convert("2147483648", Column.integer("quantity")));
        assertThrows(IllegalArgumentException.class,
                () -> convert("1.001", Column.decimal("amount", 5, 2)));
        assertThrows(IllegalArgumentException.class,
                () -> convert("10000000000.00", Column.decimal("amount", 12, 2)));
    }

    @Test
    void convertsBooleanDateLocalTimestampAndUtcTimestamp() {
        assertEquals(Boolean.TRUE, convert("t", Column.bool("enabled")));
        assertEquals(Boolean.FALSE, convert("f", Column.bool("enabled")));
        assertEquals(Boolean.TRUE, convert(" TRUE ", Column.bool("enabled")));
        assertEquals(Boolean.FALSE, convert("False", Column.bool("enabled")));
        assertEquals(Boolean.TRUE, convert("1", Column.bool("enabled")));
        assertEquals(Boolean.FALSE, convert(" 0 ", Column.bool("enabled")));
        assertEquals(LocalDate.parse("2026-12-17"), convert("2026-12-17", Column.date("created_on")));
        assertEquals(LocalDateTime.parse("2026-12-17T12:34:56.123456"),
                convert("2026-12-17 12:34:56.123456", Column.timestamp("created_at")));
        assertEquals(LocalDateTime.parse("2026-12-17T10:34:56.123456"),
                convert("2026-12-17 12:34:56.123456+02", Column.utcTimestamp("occurred_at")));

        assertThrows(IllegalArgumentException.class, () -> convert("yes", Column.bool("enabled")));
        assertEquals(LocalDateTime.parse("2026-12-17T03:34:56"),
                convert("2026-12-17T12:34:56+09:00", Column.timestamp("created_at")));
        assertThrows(IllegalArgumentException.class,
                () -> convert("2026-12-17T12:34:56", Column.utcTimestamp("occurred_at")));
        assertThrows(IllegalArgumentException.class,
                () -> convert("2026-12-17T12:34:56.1234567Z", Column.utcTimestamp("occurred_at")));
        assertEquals(LocalDateTime.parse("2026-12-17T10:34:56.123456"),
                convert("2026-12-17 12:34:56.123456+02", Column.timestamp("created_at")));
    }

    @Test
    void validatesJsonAndUtf8LengthWithoutTruncation() {
        Column json = Column.json("payment_instruction", 4000);
        assertEquals("null", convert("null", json));
        assertNull(convert("\\N", json));
        assertThrows(IllegalArgumentException.class, () -> convert("{broken", json));
        assertThrows(IllegalArgumentException.class, () -> convert("{} {}", json));
        assertThrows(IllegalArgumentException.class,
                () -> convert("漢字", Column.varchar("short_text", 10, 5)));
        assertThrows(IllegalArgumentException.class,
                () -> convert("abc", Column.varchar("short_text", 2)));
        assertEquals("漢字", convert("漢字", Column.varchar("text", 2)));
        assertEquals("serialized-context", convert("serialized-context", Column.clob("serialized_context")));
    }

    @Test
    void bindRowValidatesAllValuesBeforeChangingStatement() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        assertThrows(IllegalArgumentException.class, () -> bindRow(statement, 1,
                List.of("first", "not-an-int"),
                List.of(Column.varchar("name", 20), Column.integer("quantity"))));

        verifyNoInteractions(statement);
    }
}