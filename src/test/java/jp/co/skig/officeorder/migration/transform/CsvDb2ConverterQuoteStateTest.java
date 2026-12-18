package jp.co.skig.officeorder.migration.transform;

import java.sql.PreparedStatement;
import java.sql.Types;
import java.io.Reader;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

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
        verify(statement).setObject(2, LocalDateTime.parse("2026-12-18T12:34:56.123456"),
                Types.TIMESTAMP);
        verify(statement).setObject(3, LocalDateTime.parse("2026-12-18T03:34:56.123456"),
                Types.TIMESTAMP);
        verify(statement).setCharacterStream(eq(4), any(Reader.class), eq(4L));
    }
}
