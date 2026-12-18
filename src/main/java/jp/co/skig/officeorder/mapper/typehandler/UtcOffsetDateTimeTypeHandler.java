package jp.co.skig.officeorder.mapper.typehandler;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Calendar;
import java.util.Objects;
import java.util.TimeZone;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

/**
 * Db2 の {@code TIMESTAMP(6)}（UTC 保存）と Java の {@link OffsetDateTime} を相互変換する
 * TypeHandler。
 *
 * <ul>
 * <li>書き込み時: {@link OffsetDateTime} を UTC の
 * {@link Instant}（マイクロ秒精度へ切り捨て）に変換し、UTC Calendar 付きで書き込む。</li>
 * <li>読み込み時: Db2 の値を UTC Calendar 付きで読み取り、アプリ標準タイムゾーン（例: Asia/Tokyo）の
 * {@link OffsetDateTime} として返す。</li>
 * </ul>
 */
public class UtcOffsetDateTimeTypeHandler extends BaseTypeHandler<OffsetDateTime> {

    private static final TimeZone UTC_TIME_ZONE = TimeZone.getTimeZone(ZoneOffset.UTC);

    private final ZoneId appZoneId;

    public UtcOffsetDateTimeTypeHandler(ZoneId appZoneId) {
        this.appZoneId = Objects.requireNonNull(appZoneId, "appZoneId must not be null");
    }

    @Override
    public void setParameter(PreparedStatement ps, int i, OffsetDateTime parameter, JdbcType jdbcType)
            throws SQLException {
        if (parameter == null) {
            ps.setNull(i, Types.TIMESTAMP);
            return;
        }
        setNonNullParameter(ps, i, parameter, jdbcType);
    }

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, OffsetDateTime parameter, JdbcType jdbcType)
            throws SQLException {
        Instant truncatedUtcInstant = parameter.toInstant().truncatedTo(ChronoUnit.MICROS);
        ps.setTimestamp(i, Timestamp.from(truncatedUtcInstant), newUtcCalendar());
    }

    @Override
    public OffsetDateTime getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return toOffsetDateTime(rs.getTimestamp(columnName, newUtcCalendar()));
    }

    @Override
    public OffsetDateTime getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return toOffsetDateTime(rs.getTimestamp(columnIndex, newUtcCalendar()));
    }

    @Override
    public OffsetDateTime getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return toOffsetDateTime(cs.getTimestamp(columnIndex, newUtcCalendar()));
    }

    private OffsetDateTime toOffsetDateTime(Timestamp timestamp) {
        if (timestamp == null) {
            return null;
        }
        return timestamp.toInstant().atZone(appZoneId).toOffsetDateTime();
    }

    private static Calendar newUtcCalendar() {
        return Calendar.getInstance(UTC_TIME_ZONE);
    }
}