package jp.co.skig.officeorder.migration.transform;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.io.Reader;
import java.io.StringWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

class CsvDb2ConverterQuoteStateTest {

    @Test
    void distinguishesNullMarkerQuotedNullMarkerAndQuotedEmptyString() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        CsvDb2Converter.bindRow(statement, 1, List.of("\\N", "\\N", ""),
                List.of(false, true, true),
                List.of(CsvDb2Converter.Column.varchar("plain_value", 10),
                        CsvDb2Converter.Column.varchar("quoted_value", 10),
                        CsvDb2Converter.Column.varchar("quoted_empty", 10)));

        verify(statement).setNull(1, Types.VARCHAR);
        verify(statement).setString(2, "\\N");
        verify(statement).setString(3, "");
        assertEquals("\\N", CsvDb2Converter.convert("\\N",
                CsvDb2Converter.Column.varchar("quoted_value", 10), true));
        assertEquals("", CsvDb2Converter.convert("",
                CsvDb2Converter.Column.varchar("quoted_empty", 10), true));
    }

    @Test
    void keepsLegacyBindRowApiTreatingNullMarkerAsNull() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        CsvDb2Converter.bindRow(statement, 1, List.of("\\N", ""),
                List.of(CsvDb2Converter.Column.varchar("nullable", 10),
                        CsvDb2Converter.Column.varchar("empty", 10)));

        verify(statement).setNull(1, Types.VARCHAR);
        verify(statement).setString(2, "");
    }

    @Test
    void rejectsJsonWithTrailingNonJsonTokens() {
        assertThrows(IllegalArgumentException.class,
                () -> CsvDb2Converter.convert("{\"name\":\"test\"} extra",
                        CsvDb2Converter.Column.json("payload", 100)));
        assertThrows(IllegalArgumentException.class,
                () -> CsvDb2Converter.convert("[1,2] true",
                        CsvDb2Converter.Column.json("payload", 100)));
    }

    @Test
    void validatesJsonNullEmptyWhitespaceAndInvalidValues() {
        CsvDb2Converter.Column json = CsvDb2Converter.Column.json("payload", 100);

        assertEquals("null", CsvDb2Converter.convert("null", json));
        assertNull(CsvDb2Converter.convert("\\N", json));
        assertThrows(IllegalArgumentException.class, () -> CsvDb2Converter.convert("", json));
        assertThrows(IllegalArgumentException.class, () -> CsvDb2Converter.convert("  ", json));
        assertThrows(IllegalArgumentException.class, () -> CsvDb2Converter.convert("{broken", json));
    }

    @Test
    void rejectsMismatchedQuotedFlagsAndMalformedUnicode() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        assertThrows(IllegalArgumentException.class, () -> CsvDb2Converter.bindRow(statement, 1,
                List.of("value"), List.of(), List.of(CsvDb2Converter.Column.varchar("value", 10))));
        assertThrows(IllegalArgumentException.class,
                () -> CsvDb2Converter.convert("\uD800", CsvDb2Converter.Column.varchar("value", 10)));
    }

    @Test
    void usesJdbc42TemporalSettersAndCharacterStreamForClob() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        CsvDb2Converter.bindRow(statement, 1,
                List.of("2026-12-18", "2026-12-18 12:34:56.123456",
                        "2026-12-18T12:34:56.123456+09:00", "text"),
                List.of(false, false, false, false),
                List.of(CsvDb2Converter.Column.date("created_on"),
                        CsvDb2Converter.Column.timestamp("created_at"),
                        CsvDb2Converter.Column.utcTimestamp("updated_at"),
                        CsvDb2Converter.Column.clob("body")));

        verify(statement).setObject(1, LocalDate.parse("2026-12-18"), Types.DATE);
        verify(statement).setObject(2,
                Timestamp.valueOf(LocalDateTime.parse("2026-12-18T12:34:56.123456")), Types.TIMESTAMP);
        verify(statement).setObject(3,
                Timestamp.valueOf(LocalDateTime.parse("2026-12-18T03:34:56.123456")), Types.TIMESTAMP);
        verify(statement).setCharacterStream(eq(4), any(Reader.class), eq(4L));
    }

    @Test
    void bindsBooleanAndTimestampWithExplicitDb2JdbcTypes() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        CsvDb2Converter.bindRow(statement, 1,
                List.of(" T ", "2026-11-05 08:17:58.131304+00", "\\N", "\\N"),
                List.of(false, false, false, false),
                List.of(CsvDb2Converter.Column.bool("is_active"),
                        CsvDb2Converter.Column.utcTimestamp("created_at"),
                        CsvDb2Converter.Column.bool("nullable_boolean"),
                        CsvDb2Converter.Column.timestamp("nullable_timestamp")));

        verify(statement).setObject(1, Boolean.TRUE, Types.BOOLEAN);
        verify(statement).setObject(2,
                Timestamp.valueOf(LocalDateTime.parse("2026-11-05T08:17:58.131304")), Types.TIMESTAMP);
        verify(statement).setNull(3, Types.BOOLEAN);
        verify(statement).setNull(4, Types.TIMESTAMP);
    }

    @Test
    void convertsUtcOffsetsAndEnforcesSixFractionalDigits() {
        CsvDb2Converter.Column utcTimestamp = CsvDb2Converter.Column.utcTimestamp("occurred_at");

        assertEquals(LocalDateTime.parse("2026-12-18T12:34:56.123456"),
                CsvDb2Converter.convert("2026-12-18T12:34:56.123456Z", utcTimestamp));
        assertEquals(LocalDateTime.parse("2026-12-18T03:34:56.123456"),
                CsvDb2Converter.convert("2026-12-18 12:34:56.123456+09:00", utcTimestamp));
        assertEquals(LocalDateTime.parse("2026-12-18T17:34:56.123456"),
                CsvDb2Converter.convert("2026-12-18T12:34:56.123456-05:00", utcTimestamp));
        assertThrows(IllegalArgumentException.class,
                () -> CsvDb2Converter.convert("2026-12-18T12:34:56.1234567Z", utcTimestamp));
        assertThrows(IllegalArgumentException.class,
                () -> CsvDb2Converter.convert("2026-02-30", CsvDb2Converter.Column.date("invalid_date")));
        assertThrows(IllegalArgumentException.class,
                () -> CsvDb2Converter.convert("2026-12-18 25:00:00",
                        CsvDb2Converter.Column.timestamp("invalid_timestamp")));
    }

    @Test
    void clobCharacterStreamContainsJapaneseAndSupplementaryCharacters() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);
        AtomicReference<String> capturedContent = new AtomicReference<>();
        doAnswer(invocation -> {
            Reader reader = invocation.getArgument(1);
            StringWriter content = new StringWriter();
            reader.transferTo(content);
            capturedContent.set(content.toString());
            return null;
        }).when(statement).setCharacterStream(eq(1), any(Reader.class), eq(5L));

        String text = "日本語🙂";
        CsvDb2Converter.bindRow(statement, 1, List.of(text), List.of(false),
                List.of(CsvDb2Converter.Column.clob("body")));

        assertEquals(text, capturedContent.get());
    }
}
