package jp.co.skig.officeorder.integration.postgres;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import jp.co.skig.officeorder.mapper.BatchMapper;
import jp.co.skig.officeorder.mapper.row.BatchOrderProductOccurrenceMapperRow;
import jp.co.skig.officeorder.mapper.row.BatchPopularRankingCandidateMapperRow;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class BatchMapperIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BatchMapper batchMapper;

    @DynamicPropertySource
    static void configurePostgreSql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_URL"));
        registry.add("spring.datasource.username", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_USERNAME"));
        registry.add("spring.datasource.password", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Test
    @Transactional
    void selectPopularRankingCandidatesAggregatesEligibleSalesByProduct() {
        OffsetDateTime asOf = OffsetDateTime.parse("2099-06-15T12:00:00Z");
        long firstProduct = insertProduct("Batch first", asOf.minusYears(1), null);
        long secondProduct = insertProduct("Batch second", asOf.minusYears(1), null);
        long notYetOnSale = insertProduct("Batch future", asOf.plusDays(1), null);
        long endedSale = insertProduct("Batch ended", asOf.minusYears(1), asOf);
        String firstCode = insertVariant(firstProduct, "batch-first-a");
        String secondCode = insertVariant(firstProduct, "batch-first-b");
        String secondProductCode = insertVariant(secondProduct, "batch-second");
        String futureCode = insertVariant(notYetOnSale, "batch-future");
        String endedCode = insertVariant(endedSale, "batch-ended");

        insertOrder(asOf.minusDays(2), "received", firstCode, 2);
        insertOrder(asOf.minusDays(1), "completed", secondCode, 3);
        insertOrder(asOf.minusDays(1), "cancelled", firstCode, 99);
        insertOrder(asOf.minusDays(1), "received", futureCode, 20);
        insertOrder(asOf.minusDays(1), "received", endedCode, 30);
        insertOrder(asOf.minusMonths(2), "received", secondProductCode, 50);

        List<BatchPopularRankingCandidateMapperRow> candidates =
                batchMapper.selectPopularRankingCandidates(asOf.minusMonths(1), asOf);

        assertEquals(List.of(firstProduct), candidates.stream()
                .map(BatchPopularRankingCandidateMapperRow::productId).toList());
        assertEquals(List.of(5), candidates.stream()
                .map(BatchPopularRankingCandidateMapperRow::soldQuantity1m).toList());
    }

    @Test
    @Transactional
    void rankingWritesDeleteOnlyTheRequestedDateAndInsertOneRow() {
        long productId = insertProduct("Batch ranking write", OffsetDateTime.parse("2020-01-01T00:00:00Z"), null);
        LocalDate date = LocalDate.of(2025, 7, 1);
        jdbcTemplate.update("""
                INSERT INTO popular_product_rankings (ranking_date, rank, product_id, sold_quantity_1m)
                VALUES (?, 1, ?, 4), (?, 1, ?, 9)
                """, date, productId, date.plusDays(1), insertProduct(
                "Batch ranking other date", OffsetDateTime.parse("2020-01-01T00:00:00Z"), null));

        assertEquals(1, batchMapper.deletePopularRankingsByDate(date));
        assertEquals(1, batchMapper.insertPopularRanking(date, 1, productId, 7));
        assertEquals(7, jdbcTemplate.queryForObject("""
                SELECT sold_quantity_1m FROM popular_product_rankings
                WHERE ranking_date = ? AND product_id = ?
                """, Integer.class, date, productId));
        assertEquals(1, jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM popular_product_rankings WHERE ranking_date = ?
                """, Integer.class, date.plusDays(1)));
    }

    @Test
    @Transactional
    void selectOrderProductOccurrencesGroupsPerOrderAndExcludesCancelledOrders() {
        OffsetDateTime sinceAt = OffsetDateTime.parse("2025-08-01T00:00:00Z");
        long firstProduct = insertProduct("Occurrence first", sinceAt.minusYears(1), null);
        long secondProduct = insertProduct("Occurrence second", sinceAt.minusYears(1), null);
        String firstVariantA = insertVariant(firstProduct, "occ-first-a");
        String firstVariantB = insertVariant(firstProduct, "occ-first-b");
        String secondVariant = insertVariant(secondProduct, "occ-second");
        long orderId = insertOrder(sinceAt.plusDays(1), "received", firstVariantA, 1);
        jdbcTemplate.update("INSERT INTO order_items (order_id, product_code, product_name, color_name) VALUES (?, ?, 'First', 'Color')",
                orderId, firstVariantB);
        jdbcTemplate.update("INSERT INTO order_items (order_id, product_code, product_name, color_name) VALUES (?, ?, 'Second', 'Color')",
                orderId, secondVariant);
        insertOrder(sinceAt.plusDays(2), "cancelled", firstVariantA, 1);
        insertOrder(sinceAt.minusSeconds(1), "received", firstVariantA, 1);

        List<BatchOrderProductOccurrenceMapperRow> rows = batchMapper.selectOrderProductOccurrences(sinceAt);

        assertEquals(2, rows.size());
        assertEquals(orderId, rows.get(0).orderId());
        assertEquals(firstProduct, rows.get(0).productId());
        assertEquals(orderId, rows.get(1).orderId());
        assertEquals(secondProduct, rows.get(1).productId());
    }

    @Test
    @Transactional
    void recommendedRelatedWritesDeleteOnlyRequestedDateAndInsertOneRow() {
        long source = insertProduct("Related source", OffsetDateTime.parse("2020-01-01T00:00:00Z"), null);
        long target = insertProduct("Related target", OffsetDateTime.parse("2020-01-01T00:00:00Z"), null);
        LocalDate date = LocalDate.of(2025, 9, 1);
        jdbcTemplate.update("""
                INSERT INTO recommended_related_products
                    (recommendation_date, source_product_id, rank, recommended_product_id, score)
                VALUES (?, ?, 1, ?, 0.500000), (?, ?, 1, ?, 0.800000)
                """, date, source, target, date.plusDays(1), source, target);

        assertEquals(1, batchMapper.deleteRecommendedRelatedByDate(date));
        assertEquals(1, batchMapper.insertRecommendedRelated(date, source, 1, target, new BigDecimal("0.750000")));
        assertEquals(new BigDecimal("0.750000"), jdbcTemplate.queryForObject("""
                SELECT score FROM recommended_related_products
                WHERE recommendation_date = ? AND source_product_id = ? AND rank = 1
                """, BigDecimal.class, date, source));
        assertEquals(1, jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM recommended_related_products WHERE recommendation_date = ?
                """, Integer.class, date.plusDays(1)));
    }

    private long insertProduct(String name, OffsetDateTime start, OffsetDateTime end) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO products (product_name, category_id, sale_start_at, sale_end_at)
                VALUES (?, 'desk', ?, ?)
                RETURNING product_id
                """, Long.class, name, start, end);
    }

    private String insertVariant(long productId, String code) {
        long colorId = jdbcTemplate.queryForObject("""
                INSERT INTO colors (color_name, color_code) VALUES (?, ?) RETURNING color_id
                """, Long.class, code, uniqueColorCode(code));
        jdbcTemplate.update("""
                INSERT INTO product_variants (product_id, product_code, color_id, unit_price, stock_quantity)
                VALUES (?, ?, ?, 100, 10)
                """, productId, code, colorId);
        return code;
    }

    private long insertOrder(OffsetDateTime orderDate, String status, String productCode, int quantity) {
        long orderId = jdbcTemplate.queryForObject("""
                INSERT INTO orders (
                    order_number, order_datetime, order_status, customer_type, personal_or_corporate,
                    customer_last_name, customer_first_name, customer_last_name_kana, customer_first_name_kana,
                    customer_email, daytime_phone, shipping_postal_code, shipping_prefecture, shipping_city,
                    shipping_address_line, shipping_floor, shipping_has_elevator, payment_method, shipping_method
                ) VALUES (?, ?, ?, 'guest', 'personal', 'Test', 'User', 'Test', 'User',
                    'batch@example.invalid', '0312345678', '1000001', 'Tokyo', 'Chiyoda', '1-1',
                    1, FALSE, 'bank_transfer', 'normal')
                RETURNING order_id
                """, Long.class, UUID.randomUUID().toString().substring(0, 20), orderDate, status);
        jdbcTemplate.update("""
                INSERT INTO order_items (order_id, product_code, product_name, color_name, quantity)
                VALUES (?, ?, 'Batch product', 'Batch color', ?)
                """, orderId, productCode, quantity);
        return orderId;
    }

    private String uniqueColorCode(String seed) {
        int value = Math.floorMod(seed.hashCode(), 0xFFFFFF);
        return String.format("#%06X", value);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
