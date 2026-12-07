package jp.co.skig.officeorder.mapper;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jp.co.skig.officeorder.mapper.row.BatchOrderProductOccurrenceMapperRow;
import jp.co.skig.officeorder.mapper.row.BatchPopularRankingCandidateMapperRow;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Db2MapperTest
class BatchMapperTest {

    private static final ZoneOffset JST = ZoneOffset.ofHours(9);

    @Autowired
    private BatchMapper batchMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void selectPopularRankingCandidates_shouldAggregateFilterAndSortCorrectly() {
        // @Transactional により終了時にロールバックされるため既存受注へ影響しない
        jdbcTemplate.update("DELETE FROM orders");

        OffsetDateTime asOf = OffsetDateTime.of(2026, 12, 7, 12, 0, 0, 0, JST);
        OffsetDateTime sinceAt = asOf.minusMonths(1);

        Long color1 = insertColor("ランキング色1");
        Long color2 = insertColor("ランキング色2");

        Long productA = insertProduct("商品A", asOf.minusMonths(2), null);
        Long productB = insertProduct("商品B", asOf.minusMonths(2), asOf.plusDays(5));
        Long productC = insertProduct("商品C", asOf.minusMonths(2), null);
        Long endedProduct = insertProduct("販売終了商品", asOf.minusMonths(2), asOf);

        String codeA1 = uniqueCode("PA1");
        String codeA2 = uniqueCode("PA2");
        String codeB = uniqueCode("PB1");
        String codeC = uniqueCode("PC1");
        String codeEnded = uniqueCode("PEN");

        insertVariant(productA, codeA1, color1);
        insertVariant(productA, codeA2, color2);
        insertVariant(productB, codeB, color1);
        insertVariant(productC, codeC, color1);
        insertVariant(endedProduct, codeEnded, color1);

        // 対象注文1：商品Aを色違いで計5個、商品Bを8個、販売終了商品を20個
        Long order1 = insertOrder(sinceAt.plusDays(1), "completed");
        insertOrderItem(order1, codeA1, "商品A", "ランキング色1", 2);
        insertOrderItem(order1, codeA2, "商品A", "ランキング色2", 3);
        insertOrderItem(order1, codeB, "商品B", "ランキング色1", 8);
        insertOrderItem(order1, codeEnded, "販売終了商品", "ランキング色1", 20);

        // 対象注文2（境界 sinceAt ちょうど）：商品Cを5個（商品Aと同数 -> product_id昇順）
        Long order2 = insertOrder(sinceAt, "received");
        insertOrderItem(order2, codeC, "商品C", "ランキング色1", 5);

        // 対象外注文：キャンセル済み
        Long cancelledOrder = insertOrder(asOf.minusDays(1), "cancelled");
        insertOrderItem(cancelledOrder, codeC, "商品C", "ランキング色1", 50);

        // 対象外注文：集計期間より前
        Long oldOrder = insertOrder(sinceAt.minusSeconds(1), "completed");
        insertOrderItem(oldOrder, codeA1, "商品A", "ランキング色1", 30);

        List<BatchPopularRankingCandidateMapperRow> actual = batchMapper.selectPopularRankingCandidates(sinceAt, asOf);

        assertEquals(3, actual.size());
        assertEquals(new BatchPopularRankingCandidateMapperRow(productB, 8), actual.get(0));
        assertEquals(new BatchPopularRankingCandidateMapperRow(productA, 5), actual.get(1));
        assertEquals(new BatchPopularRankingCandidateMapperRow(productC, 5), actual.get(2));
    }

    @Test
    void selectPopularRankingCandidates_shouldLimitToTop10RowsWithFetchFirst() {
        jdbcTemplate.update("DELETE FROM orders");

        OffsetDateTime asOf = OffsetDateTime.of(2026, 12, 7, 12, 0, 0, 0, JST);
        OffsetDateTime sinceAt = asOf.minusMonths(1);
        Long colorId = insertColor("上限確認色");
        Long orderId = insertOrder(asOf.minusDays(1), "completed");

        List<Long> productIds = new ArrayList<>();
        for (int i = 1; i <= 11; i++) {
            Long productId = insertProduct("上位確認商品" + i, asOf.minusMonths(2), null);
            String code = uniqueCode("T" + i);
            insertVariant(productId, code, colorId);
            insertOrderItem(orderId, code, "上位確認商品" + i, "上限確認色", i);
            productIds.add(productId);
        }

        List<BatchPopularRankingCandidateMapperRow> actual = batchMapper.selectPopularRankingCandidates(sinceAt, asOf);

        assertEquals(10, actual.size());
        assertEquals(productIds.get(10), actual.get(0).productId());
        assertEquals(11, actual.get(0).soldQuantity1m());
        assertEquals(productIds.get(1), actual.get(9).productId());
        assertEquals(2, actual.get(9).soldQuantity1m());
    }

    @Test
    void insertPopularRanking_andDeleteByDate_shouldManageRowsPerRankingDate() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 7, 12, 0, 0, 0, JST);
        Long product1 = insertProduct("ランキング登録商品1", now.minusDays(10), null);
        Long product2 = insertProduct("ランキング登録商品2", now.minusDays(10), null);

        LocalDate targetDate = LocalDate.of(2099, 1, 10);
        LocalDate otherDate = LocalDate.of(2099, 1, 11);

        assertEquals(1, batchMapper.insertPopularRanking(targetDate, 1, product1, 15));
        assertEquals(1, batchMapper.insertPopularRanking(targetDate, 2, product2, 9));
        assertEquals(1, batchMapper.insertPopularRanking(otherDate, 1, product1, 7));

        Map<String, Object> saved = jdbcTemplate.queryForMap(
                "SELECT product_id, sold_quantity_1m, created_at, updated_at "
                        + "FROM popular_product_rankings WHERE ranking_date = ? AND rank = ?",
                java.sql.Date.valueOf(targetDate),
                1);
        assertEquals(product1, ((Number) saved.get("product_id")).longValue());
        assertEquals(15, ((Number) saved.get("sold_quantity_1m")).intValue());
        assertNotNull(saved.get("created_at"));
        assertNotNull(saved.get("updated_at"));

        int deleted = batchMapper.deletePopularRankingsByDate(targetDate);
        assertEquals(2, deleted);

        Integer remainingTarget = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM popular_product_rankings WHERE ranking_date = ?",
                Integer.class,
                java.sql.Date.valueOf(targetDate));
        Integer remainingOther = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM popular_product_rankings WHERE ranking_date = ?",
                Integer.class,
                java.sql.Date.valueOf(otherDate));
        assertEquals(0, remainingTarget);
        assertEquals(1, remainingOther);
    }

    @Test
    void selectOrderProductOccurrences_shouldDeduplicateByOrderAndProductExcludingCancelledAndOld() {
        jdbcTemplate.update("DELETE FROM orders");

        OffsetDateTime sinceAt = OffsetDateTime.of(2026, 11, 7, 12, 0, 0, 0, JST);
        Long color1 = insertColor("共起色1");
        Long color2 = insertColor("共起色2");

        Long product1 = insertProduct("共起商品1", sinceAt.minusMonths(1), null);
        Long product2 = insertProduct("共起商品2", sinceAt.minusMonths(1), null);

        String code1A = uniqueCode("O1A");
        String code1B = uniqueCode("O1B");
        String code2 = uniqueCode("O2A");

        insertVariant(product1, code1A, color1);
        insertVariant(product1, code1B, color2);
        insertVariant(product2, code2, color1);

        // 対象注文1：product1 を色違い2明細 + product2 を1明細 -> 重複排除で2行になるべき
        Long order1 = insertOrder(sinceAt.plusDays(1), "completed");
        insertOrderItem(order1, code1A, "共起商品1", "共起色1", 1);
        insertOrderItem(order1, code1B, "共起商品1", "共起色2", 2);
        insertOrderItem(order1, code2, "共起商品2", "共起色1", 1);

        // 対象注文2：product2 のみ
        Long order2 = insertOrder(sinceAt.plusDays(2), "processing");
        insertOrderItem(order2, code2, "共起商品2", "共起色1", 1);

        // 対象外：キャンセル注文・期間外注文
        Long cancelledOrder = insertOrder(sinceAt.plusDays(3), "cancelled");
        insertOrderItem(cancelledOrder, code1A, "共起商品1", "共起色1", 1);
        Long oldOrder = insertOrder(sinceAt.minusMinutes(1), "completed");
        insertOrderItem(oldOrder, code1A, "共起商品1", "共起色1", 1);

        List<BatchOrderProductOccurrenceMapperRow> actual = batchMapper.selectOrderProductOccurrences(sinceAt);

        assertEquals(3, actual.size());
        assertEquals(new BatchOrderProductOccurrenceMapperRow(order1, product1), actual.get(0));
        assertEquals(new BatchOrderProductOccurrenceMapperRow(order1, product2), actual.get(1));
        assertEquals(new BatchOrderProductOccurrenceMapperRow(order2, product2), actual.get(2));
    }

    @Test
    void insertRecommendedRelated_andDeleteByDate_shouldManageRowsPerRecommendationDate() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 7, 12, 0, 0, 0, JST);
        Long sourceProduct = insertProduct("関連元商品", now.minusDays(10), null);
        Long targetProduct1 = insertProduct("おすすめ商品1", now.minusDays(10), null);
        Long targetProduct2 = insertProduct("おすすめ商品2", now.minusDays(10), null);

        LocalDate targetDate = LocalDate.of(2099, 2, 10);
        LocalDate otherDate = LocalDate.of(2099, 2, 11);

        assertEquals(1, batchMapper.insertRecommendedRelated(
                targetDate, sourceProduct, 1, targetProduct1, new BigDecimal("0.875000")));
        assertEquals(1, batchMapper.insertRecommendedRelated(
                targetDate, sourceProduct, 2, targetProduct2, new BigDecimal("0.625000")));
        assertEquals(1, batchMapper.insertRecommendedRelated(
                otherDate, sourceProduct, 1, targetProduct1, new BigDecimal("0.500000")));

        Map<String, Object> saved = jdbcTemplate.queryForMap(
                "SELECT recommended_product_id, score, created_at, updated_at "
                        + "FROM recommended_related_products "
                        + "WHERE recommendation_date = ? AND source_product_id = ? AND rank = ?",
                java.sql.Date.valueOf(targetDate),
                sourceProduct,
                1);
        assertEquals(targetProduct1, ((Number) saved.get("recommended_product_id")).longValue());
        assertEquals(0, new BigDecimal("0.875000").compareTo((BigDecimal) saved.get("score")));
        assertNotNull(saved.get("created_at"));
        assertNotNull(saved.get("updated_at"));

        int deleted = batchMapper.deleteRecommendedRelatedByDate(targetDate);
        assertEquals(2, deleted);

        Integer remainingTarget = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM recommended_related_products WHERE recommendation_date = ?",
                Integer.class,
                java.sql.Date.valueOf(targetDate));
        Integer remainingOther = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM recommended_related_products WHERE recommendation_date = ?",
                Integer.class,
                java.sql.Date.valueOf(otherDate));
        assertEquals(0, remainingTarget);
        assertEquals(1, remainingOther);
    }

    private Long insertColor(String prefix) {
        String name = prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String hex = "#" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        String sql = """
                SELECT color_id
                FROM FINAL TABLE (
                    INSERT INTO colors (
                        color_name,
                        color_code,
                        swatch_type,
                        sort_order,
                        is_active
                    ) VALUES (?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, name),
                new SqlParameterValue(Types.CHAR, hex),
                new SqlParameterValue(Types.VARCHAR, "solid"),
                new SqlParameterValue(Types.INTEGER, 0),
                new SqlParameterValue(Types.BOOLEAN, true));
    }

    private Long insertProduct(String productName, OffsetDateTime saleStartAt, OffsetDateTime saleEndAt) {
        String sql = """
                SELECT product_id
                FROM FINAL TABLE (
                    INSERT INTO products (
                        product_name,
                        category_id,
                        description,
                        assembly_available,
                        assembly_fee,
                        has_variation,
                        variation_group_id,
                        variation_name,
                        sale_start_at,
                        sale_end_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, productName),
                new SqlParameterValue(Types.VARCHAR, "desk"),
                new SqlParameterValue(Types.VARCHAR, "バッチテスト商品"),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.DECIMAL, BigDecimal.ZERO),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.BIGINT, null),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.TIMESTAMP, toTimestamp(saleStartAt)),
                new SqlParameterValue(Types.TIMESTAMP, toTimestamp(saleEndAt)));
    }

    private void insertVariant(Long productId, String productCode, Long colorId) {
        String sql = """
                INSERT INTO product_variants (
                    product_id,
                    product_code,
                    color_id,
                    unit_price,
                    stock_quantity
                ) VALUES (?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.BIGINT, productId),
                new SqlParameterValue(Types.VARCHAR, productCode),
                new SqlParameterValue(Types.BIGINT, colorId),
                new SqlParameterValue(Types.DECIMAL, new BigDecimal("10000")),
                new SqlParameterValue(Types.INTEGER, 100));
    }

    private Long insertOrder(OffsetDateTime orderDatetime, String orderStatus) {
        String orderNumber = "ORD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        String sql = """
                SELECT order_id
                FROM FINAL TABLE (
                    INSERT INTO orders (
                        order_number,
                        order_datetime,
                        order_status,
                        customer_type,
                        personal_or_corporate,
                        member_id,
                        customer_last_name,
                        customer_first_name,
                        customer_last_name_kana,
                        customer_first_name_kana,
                        company_name,
                        department_name,
                        customer_email,
                        daytime_phone,
                        shipping_fax,
                        shipping_postal_code,
                        shipping_prefecture,
                        shipping_city,
                        shipping_address_line,
                        shipping_floor,
                        shipping_has_elevator,
                        payment_method,
                        payment_instruction,
                        shipping_method,
                        shipping_fee,
                        assembly_fee_total,
                        subtotal_amount,
                        tax_amount,
                        total_amount,
                        receipt_issued,
                        note
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, orderNumber),
                new SqlParameterValue(Types.TIMESTAMP, toTimestamp(orderDatetime)),
                new SqlParameterValue(Types.VARCHAR, orderStatus),
                new SqlParameterValue(Types.VARCHAR, "guest"),
                new SqlParameterValue(Types.VARCHAR, "personal"),
                new SqlParameterValue(Types.BIGINT, null),
                new SqlParameterValue(Types.VARCHAR, "注文"),
                new SqlParameterValue(Types.VARCHAR, "太郎"),
                new SqlParameterValue(Types.VARCHAR, "チュウモン"),
                new SqlParameterValue(Types.VARCHAR, "タロウ"),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.VARCHAR, "batch-test@example.com"),
                new SqlParameterValue(Types.VARCHAR, "0312345678"),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.CHAR, "1000001"),
                new SqlParameterValue(Types.VARCHAR, "東京都"),
                new SqlParameterValue(Types.VARCHAR, "千代田区"),
                new SqlParameterValue(Types.VARCHAR, "千代田1-1"),
                new SqlParameterValue(Types.INTEGER, 1),
                new SqlParameterValue(Types.BOOLEAN, true),
                new SqlParameterValue(Types.VARCHAR, "bank_transfer"),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.VARCHAR, "normal"),
                new SqlParameterValue(Types.DECIMAL, BigDecimal.ZERO),
                new SqlParameterValue(Types.DECIMAL, BigDecimal.ZERO),
                new SqlParameterValue(Types.DECIMAL, new BigDecimal("10000")),
                new SqlParameterValue(Types.DECIMAL, new BigDecimal("1000")),
                new SqlParameterValue(Types.DECIMAL, new BigDecimal("11000")),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.VARCHAR, null));
    }

    private void insertOrderItem(
            Long orderId,
            String productCode,
            String productName,
            String colorName,
            int quantity) {
        String sql = """
                INSERT INTO order_items (
                    order_id,
                    product_code,
                    product_name,
                    color_name,
                    unit_price,
                    quantity,
                    line_subtotal,
                    line_tax_amount,
                    line_total_amount,
                    assembly_available,
                    assembly_fee
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        BigDecimal unitPrice = new BigDecimal("10000");
        BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
        BigDecimal tax = subtotal.divide(BigDecimal.TEN);
        BigDecimal total = subtotal.add(tax);

        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.BIGINT, orderId),
                new SqlParameterValue(Types.VARCHAR, productCode),
                new SqlParameterValue(Types.VARCHAR, productName),
                new SqlParameterValue(Types.VARCHAR, colorName),
                new SqlParameterValue(Types.DECIMAL, unitPrice),
                new SqlParameterValue(Types.INTEGER, quantity),
                new SqlParameterValue(Types.DECIMAL, subtotal),
                new SqlParameterValue(Types.DECIMAL, tax),
                new SqlParameterValue(Types.DECIMAL, total),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.DECIMAL, BigDecimal.ZERO));
    }

    private static Timestamp toTimestamp(OffsetDateTime value) {
        return value == null ? null : Timestamp.from(value.toInstant());
    }

    private static String uniqueCode(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }
}