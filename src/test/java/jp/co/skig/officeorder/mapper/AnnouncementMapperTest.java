package jp.co.skig.officeorder.mapper;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import jp.co.skig.officeorder.mapper.row.AnnouncementMapperRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Db2MapperTest
class AnnouncementMapperTest {

    private static final ZoneOffset JST = ZoneOffset.ofHours(9);

    @Autowired
    private AnnouncementMapper announcementMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        // @Transactional によりテスト終了時にロールバックされるため既存データへ影響しない
        jdbcTemplate.update("DELETE FROM announcements");
    }

    @Test
    void selectActiveAnnouncements_shouldReturnOnlyActiveAndPublishedInDescOrder() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 4, 12, 0, 0, 0, JST);

        // 取得対象（3件）
        insertAnnouncement("公開中（古い）", "要約1", "本文1", now.minusDays(2), null, true);
        insertAnnouncement("公開中（新しい）", "要約2", "本文2", now.minusDays(1), now.plusDays(1), true);
        insertAnnouncement("公開開始境界", "要約3", "本文3", now, null, true);

        // 取得対象外（未来開始・終了境界・非公開）
        insertAnnouncement("未来公開", "要約4", "本文4", now.plusMinutes(1), null, true);
        insertAnnouncement("公開終了境界", "要約5", "本文5", now.minusDays(3), now, true);
        insertAnnouncement("非公開", "要約6", "本文6", now.minusDays(1), null, false);

        List<AnnouncementMapperRow> actual = announcementMapper.selectActiveAnnouncements(null, now);

        assertEquals(3, actual.size());
        assertEquals(
                List.of("公開開始境界", "公開中（新しい）", "公開中（古い）"),
                actual.stream().map(AnnouncementMapperRow::title).toList());
        assertNotNull(actual.get(0).announcementId());
        assertNotNull(actual.get(0).publishedStartAt());
    }

    @Test
    void selectActiveAnnouncements_shouldLimitRowsWithFetchFirst() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 4, 12, 0, 0, 0, JST);

        insertAnnouncement("3番目", "要約1", "本文1", now.minusDays(3), null, true);
        insertAnnouncement("2番目", "要約2", "本文2", now.minusDays(2), null, true);
        insertAnnouncement("最新", "要約3", "本文3", now.minusDays(1), null, true);

        List<AnnouncementMapperRow> actual = announcementMapper.selectActiveAnnouncements(2, now);

        assertEquals(2, actual.size());
        assertEquals(
                List.of("最新", "2番目"),
                actual.stream().map(AnnouncementMapperRow::title).toList());
    }

    @Test
    void selectActiveAnnouncements_shouldFallbackToSummaryWhenBodyIsNullOrEmpty() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 4, 12, 0, 0, 0, JST);

        insertAnnouncement("本文あり", "要約1", "本文テキスト", now.minusHours(1), null, true);
        insertAnnouncement("本文NULL", "要約フォールバック(NULL)", null, now.minusHours(2), null, true);
        insertAnnouncement("本文空文字", "要約フォールバック(空文字)", "", now.minusHours(3), null, true);

        List<AnnouncementMapperRow> actual = announcementMapper.selectActiveAnnouncements(null, now);

        assertEquals(3, actual.size());
        assertEquals(
                List.of("本文テキスト", "要約フォールバック(NULL)", "要約フォールバック(空文字)"),
                actual.stream().map(AnnouncementMapperRow::body).toList());
    }

    private void insertAnnouncement(
            String title,
            String summary,
            String body,
            OffsetDateTime publishedStartAt,
            OffsetDateTime publishedEndAt,
            boolean isActive) {
        String sql = """
                INSERT INTO announcements (
                    title,
                    summary,
                    body,
                    published_start_at,
                    published_end_at,
                    is_active
                ) VALUES (?, ?, ?, ?, ?, ?)
                """;

        // DB2 は型指定なしの NULL パラメータに厳しいため SQL 型を明示する
        jdbcTemplate.update(
                sql,
                new Object[] {
                        title,
                        summary,
                        body,
                        toTimestamp(publishedStartAt),
                        toTimestamp(publishedEndAt),
                        isActive
                },
                new int[] {
                        Types.VARCHAR,
                        Types.VARCHAR,
                        Types.VARCHAR,
                        Types.TIMESTAMP,
                        Types.TIMESTAMP,
                        Types.BOOLEAN
                });
    }

    private static Timestamp toTimestamp(OffsetDateTime value) {
        return value == null ? null : Timestamp.from(value.toInstant());
    }
}