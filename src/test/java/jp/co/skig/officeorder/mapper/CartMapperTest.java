package jp.co.skig.officeorder.mapper;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import jp.co.skig.officeorder.model.cart.CartProductSnapshot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Db2MapperTest
class CartMapperTest {

    private static final ZoneOffset JST = ZoneOffset.ofHours(9);

    @Autowired
    private CartMapper cartMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void selectCartProductSnapshots_shouldReturnOnlyOnSaleVariantsMatchingIds() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 7, 14, 0, 0, 0, JST);

        String colorName1 = uniqueName("テストブラック");
        String colorName2 = uniqueName("テストホワイト");
        Long colorId1 = insertColor(colorName1);
        Long colorId2 = insertColor(colorName2);

        // 販売中（組立あり・終了日NULL）
        Long productId1 = insertProduct("テストデスクA", "desk", true, new BigDecimal("3500"), now.minusDays(5), null);
        String code1 = uniqueCode("DSK");
        Long variantId1 = insertVariant(productId1, code1, colorId1, new BigDecimal("29800"), 12);

        // 販売中（組立なし・終了日が未来）
        Long productId2 = insertProduct("テストチェアB", "chair", false, BigDecimal.ZERO, now, now.plusDays(1));
        String code2 = uniqueCode("CHR");
        Long variantId2 = insertVariant(productId2, code2, colorId2, new BigDecimal("15400"), 5);

        // 対象外1：販売開始前
        Long futureProductId = insertProduct("未発売商品", "storage", false, BigDecimal.ZERO, now.plusMinutes(1), null);
        Long futureVariantId = insertVariant(futureProductId, uniqueCode("FUT"), colorId1, new BigDecimal("9800"), 10);

        // 対象外2：販売終了境界（sale_end_at == now は対象外）
        Long endedProductId = insertProduct("販売終了商品", "desk", false, BigDecimal.ZERO, now.minusDays(10), now);
        Long endedVariantId = insertVariant(endedProductId, uniqueCode("END"), colorId2, new BigDecimal("12000"), 3);

        // 対象外3：引数に含めない販売中バリアント
        Long otherProductId = insertProduct("未選択商品", "chair", false, BigDecimal.ZERO, now.minusDays(1), null);
        insertVariant(otherProductId, uniqueCode("OTH"), colorId1, new BigDecimal("8000"), 8);

        List<CartProductSnapshot> actual = cartMapper.selectCartProductSnapshots(
                List.of(variantId1, variantId2, futureVariantId, endedVariantId),
                now);

        assertEquals(2, actual.size());
        Map<Long, CartProductSnapshot> byVariantId = actual.stream()
                .collect(Collectors.toMap(CartProductSnapshot::productVariantId, Function.identity()));

        CartProductSnapshot first = byVariantId.get(variantId1);
        assertNotNull(first);
        assertEquals(productId1, first.productId());
        assertEquals("テストデスクA", first.productName());
        assertEquals(code1, first.productCode());
        assertEquals(colorName1, first.colorName());
        assertEquals(0, new BigDecimal("29800").compareTo(first.unitPrice()));
        assertEquals(12, first.stockQuantity());
        assertTrue(first.assemblyAvailable());
        assertEquals(0, new BigDecimal("3500").compareTo(first.assemblyFee()));

        CartProductSnapshot second = byVariantId.get(variantId2);
        assertNotNull(second);
        assertEquals(productId2, second.productId());
        assertEquals("テストチェアB", second.productName());
        assertEquals(code2, second.productCode());
        assertEquals(colorName2, second.colorName());
        assertEquals(0, new BigDecimal("15400").compareTo(second.unitPrice()));
        assertEquals(5, second.stockQuantity());
        assertFalse(second.assemblyAvailable());
        assertEquals(0, BigDecimal.ZERO.compareTo(second.assemblyFee()));
    }

    @Test
    void selectCurrentTaxRatePercent_shouldReturnLatestActiveRateUsingFetchFirst() {
        jdbcTemplate.update("DELETE FROM tax_rates");

        OffsetDateTime now = OffsetDateTime.of(2026, 12, 7, 14, 0, 0, 0, JST);

        // 古い有効税率
        insertTaxRate(new BigDecimal("8.00"), now.minusYears(5), null, true);
        // 最新の有効税率（これが選ばれるべき）
        insertTaxRate(new BigDecimal("10.00"), now.minusMonths(1), now.plusYears(1), true);
        // さらに新しいが無効フラグ
        insertTaxRate(new BigDecimal("12.00"), now.minusDays(1), null, false);
        // 未来開始
        insertTaxRate(new BigDecimal("15.00"), now.plusDays(1), null, true);
        // 終了境界（effective_end_at == now は対象外）
        insertTaxRate(new BigDecimal("9.00"), now.minusDays(2), now, true);

        BigDecimal actual = cartMapper.selectCurrentTaxRatePercent(now);

        assertNotNull(actual);
        assertEquals(0, new BigDecimal("10.00").compareTo(actual));
    }

    @Test
    void selectCurrentTaxRatePercent_shouldReturnNullWhenNoActiveRateExists() {
        jdbcTemplate.update("DELETE FROM tax_rates");

        OffsetDateTime now = OffsetDateTime.of(2026, 12, 7, 14, 0, 0, 0, JST);
        insertTaxRate(new BigDecimal("10.00"), now.plusMinutes(1), null, true);

        BigDecimal actual = cartMapper.selectCurrentTaxRatePercent(now);

        assertNull(actual);
    }

    private Long insertColor(String colorName) {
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
                new SqlParameterValue(Types.VARCHAR, colorName),
                new SqlParameterValue(Types.CHAR, hex),
                new SqlParameterValue(Types.VARCHAR, "solid"),
                new SqlParameterValue(Types.INTEGER, 0),
                new SqlParameterValue(Types.BOOLEAN, true));
    }

    private Long insertProduct(
            String productName,
            String categoryId,
            boolean assemblyAvailable,
            BigDecimal assemblyFee,
            OffsetDateTime saleStartAt,
            OffsetDateTime saleEndAt) {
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
                new SqlParameterValue(Types.VARCHAR, categoryId),
                new SqlParameterValue(Types.VARCHAR, "テスト商品説明"),
                new SqlParameterValue(Types.BOOLEAN, assemblyAvailable),
                new SqlParameterValue(Types.DECIMAL, assemblyFee),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.BIGINT, null),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.TIMESTAMP, toTimestamp(saleStartAt)),
                new SqlParameterValue(Types.TIMESTAMP, toTimestamp(saleEndAt)));
    }

    private Long insertVariant(
            Long productId,
            String productCode,
            Long colorId,
            BigDecimal unitPrice,
            int stockQuantity) {
        String sql = """
                SELECT product_variant_id
                FROM FINAL TABLE (
                    INSERT INTO product_variants (
                        product_id,
                        product_code,
                        color_id,
                        unit_price,
                        stock_quantity
                    ) VALUES (?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.BIGINT, productId),
                new SqlParameterValue(Types.VARCHAR, productCode),
                new SqlParameterValue(Types.BIGINT, colorId),
                new SqlParameterValue(Types.DECIMAL, unitPrice),
                new SqlParameterValue(Types.INTEGER, stockQuantity));
    }

    private void insertTaxRate(
            BigDecimal ratePercent,
            OffsetDateTime effectiveStartAt,
            OffsetDateTime effectiveEndAt,
            boolean isActive) {
        String sql = """
                INSERT INTO tax_rates (
                    tax_rate_percent,
                    effective_start_at,
                    effective_end_at,
                    is_active
                ) VALUES (?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.DECIMAL, ratePercent),
                new SqlParameterValue(Types.TIMESTAMP, toTimestamp(effectiveStartAt)),
                new SqlParameterValue(Types.TIMESTAMP, toTimestamp(effectiveEndAt)),
                new SqlParameterValue(Types.BOOLEAN, isActive));
    }

    private static Timestamp toTimestamp(OffsetDateTime value) {
        return value == null ? null : Timestamp.from(value.toInstant());
    }

    private static String uniqueName(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private static String uniqueCode(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }
}