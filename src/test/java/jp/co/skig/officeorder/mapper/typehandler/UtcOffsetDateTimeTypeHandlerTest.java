package jp.co.skig.officeorder.mapper.typehandler;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Calendar;

import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UtcOffsetDateTimeTypeHandlerTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private final UtcOffsetDateTimeTypeHandler handler = new UtcOffsetDateTimeTypeHandler(TOKYO);

    @Test
    void setParameter_shouldConvertJstToUtcInstantTruncatedToMicrosWithUtcCalendar() throws Exception {
        PreparedStatement ps = mock(PreparedStatement.class);
        // JST 2026-12-08 12:34:56.123456789+09:00 -> UTC 2026-12-08 03:34:56.123456Z
        OffsetDateTime jst = OffsetDateTime.of(2026, 12, 8, 12, 34, 56, 123_456_789, ZoneOffset.ofHours(9));

        handler.setParameter(ps, 1, jst, JdbcType.TIMESTAMP);

        ArgumentCaptor<Timestamp> tsCaptor = ArgumentCaptor.forClass(Timestamp.class);
        ArgumentCaptor<Calendar> calCaptor = ArgumentCaptor.forClass(Calendar.class);
        verify(ps).setTimestamp(eq(1), tsCaptor.capture(), calCaptor.capture());

        assertEquals(Instant.parse("2026-12-08T03:34:56.123456Z"), tsCaptor.getValue().toInstant());
        assertEquals(0, calCaptor.getValue().getTimeZone().getRawOffset());
    }

    @Test
    void setParameter_shouldSetNullWithTimestampTypeWhenParameterIsNull() throws Exception {
        PreparedStatement ps = mock(PreparedStatement.class);

        handler.setParameter(ps, 2, null, JdbcType.NULL);

        verify(ps).setNull(2, Types.TIMESTAMP);
    }

    @Test
    void getNullableResult_shouldReadWithUtcCalendarAndConvertToAppZoneOffsetDateTime() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        Timestamp utcTs = Timestamp.from(Instant.parse("2026-12-08T03:34:56.123456Z"));
        when(rs.getTimestamp(eq("order_datetime"), any(Calendar.class))).thenReturn(utcTs);

        OffsetDateTime result = handler.getNullableResult(rs, "order_datetime");

        ArgumentCaptor<Calendar> calCaptor = ArgumentCaptor.forClass(Calendar.class);
        verify(rs).getTimestamp(eq("order_datetime"), calCaptor.capture());
        assertEquals(0, calCaptor.getValue().getTimeZone().getRawOffset());
        assertEquals(OffsetDateTime.of(2026, 12, 8, 12, 34, 56, 123_456_000, ZoneOffset.ofHours(9)), result);
    }

    @Test
    void getNullableResult_shouldReturnNullWhenDbValueIsNull() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        CallableStatement cs = mock(CallableStatement.class);
        when(rs.getTimestamp(eq(1), any(Calendar.class))).thenReturn(null);
        when(cs.getTimestamp(eq(1), any(Calendar.class))).thenReturn(null);

        assertNull(handler.getNullableResult(rs, 1));
        assertNull(handler.getNullableResult(cs, 1));
    }
}