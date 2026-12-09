package jp.co.skig.officeorder.integration.postgres;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import jp.co.skig.officeorder.mapper.AnnouncementMapper;
import jp.co.skig.officeorder.mapper.row.AnnouncementMapperRow;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class PostgreSqlMapperIntegrationTest {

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
    void connectsToPostgreSqlAndExecutesSelectOne() {
        String databaseProductName = jdbcTemplate.execute(
                (ConnectionCallback<String>) connection -> connection.getMetaData().getDatabaseProductName());

        assertEquals("PostgreSQL", databaseProductName);
        assertEquals(1, jdbcTemplate.queryForObject("SELECT 1", Integer.class));
    }

    @Test
    void announcementMapperExecutesAgainstPostgreSqlWithoutDependingOnSeedRows() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<AnnouncementMapperRow> rows = announcementMapper.selectActiveAnnouncements(0, now);

        assertNotNull(rows);
        assertTrue(rows.isEmpty());
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
