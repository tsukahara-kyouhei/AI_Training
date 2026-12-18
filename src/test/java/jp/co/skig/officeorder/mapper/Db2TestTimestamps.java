package jp.co.skig.officeorder.mapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

/**
 * {@code @Db2MapperTest} で {@code JdbcTemplate} 経由に TIMESTAMP(6)（UTC 保存）を
 * 読み書きする際の変換ヘルパー。
 */
final class Db2TestTimestamps {

    private Db2TestTimestamps() {
    }

    static Timestamp toUtcTimestamp(OffsetDateTime value) {
        if (value == null) {
            return null;
        }
        return Timestamp.valueOf(
                value.withOffsetSameInstant(ZoneOffset.UTC)
                        .truncatedTo(ChronoUnit.MICROS)
                        .toLocalDateTime());
    }

    static Timestamp toUtcTimestamp(Instant value) {
        if (value == null) {
            return null;
        }
        return toUtcTimestamp(value.atOffset(ZoneOffset.UTC));
    }
}