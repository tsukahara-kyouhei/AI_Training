package jp.co.skig.officeorder.integration.postgres;

import java.time.OffsetDateTime;
import java.util.List;

import jp.co.skig.officeorder.mapper.AnnouncementMapper;
import jp.co.skig.officeorder.mapper.row.AnnouncementMapperRow;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class AnnouncementMapperIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AnnouncementMapper announcementMapper;

    @DynamicPropertySource
    static void configurePostgreSql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_URL"));
        registry.add("spring.datasource.username", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_USERNAME"));
        registry.add("spring.datasource.password", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Test
    @Transactional
    void selectActiveAnnouncementsFiltersPeriodAndOrdersNewestFirst() {
        OffsetDateTime now = OffsetDateTime.parse("2025-06-01T12:00:00Z");
        jdbcTemplate.update("""
                INSERT INTO announcements (title, summary, body, published_start_at, published_end_at, is_active)
                VALUES ('PG newest', 'new summary', 'new body',
                        TIMESTAMPTZ '2025-05-31 12:00:00+00', NULL, TRUE)
                """);
        jdbcTemplate.update("""
                INSERT INTO announcements (title, summary, body, published_start_at, published_end_at, is_active)
                VALUES ('PG older', 'old summary', '',
                        TIMESTAMPTZ '2025-05-30 12:00:00+00', TIMESTAMPTZ '2025-07-01 12:00:00+00', TRUE)
                """);
        jdbcTemplate.update("""
                INSERT INTO announcements (title, summary, body, published_start_at, published_end_at, is_active)
                VALUES ('PG future', 'future summary', 'future body',
                        TIMESTAMPTZ '2025-06-02 12:00:00+00', NULL, TRUE)
                """);
        jdbcTemplate.update("""
                INSERT INTO announcements (title, summary, body, published_start_at, published_end_at, is_active)
                VALUES ('PG ended', 'ended summary', 'ended body',
                        TIMESTAMPTZ '2025-05-01 12:00:00+00', TIMESTAMPTZ '2025-05-31 12:00:00+00', TRUE)
                """);
        jdbcTemplate.update("""
                INSERT INTO announcements (title, summary, body, published_start_at, published_end_at, is_active)
                VALUES ('PG inactive', 'inactive summary', 'inactive body',
                        TIMESTAMPTZ '2025-05-31 12:00:00+00', NULL, FALSE)
                """);

        List<AnnouncementMapperRow> limited = announcementMapper.selectActiveAnnouncements(1, now);
        List<AnnouncementMapperRow> all = announcementMapper.selectActiveAnnouncements(null, now);

        assertEquals(1, limited.size());
        assertEquals("PG newest", limited.get(0).title());
        assertEquals("new body", limited.get(0).body());
        assertEquals(2, all.stream().filter(row ->
                row.title().equals("PG newest") || row.title().equals("PG older")).count());
        assertTrue(all.stream().anyMatch(row -> row.title().equals("PG older") && row.body().equals("old summary")));
        assertTrue(all.stream().noneMatch(row ->
                row.title().equals("PG future") || row.title().equals("PG ended") || row.title().equals("PG inactive")));
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
