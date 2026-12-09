package jp.co.skig.officeorder.integration.postgres;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jp.co.skig.officeorder.mapper.ProductMapper;
import jp.co.skig.officeorder.mapper.row.ProductDetailMapperRow;
import jp.co.skig.officeorder.mapper.row.ProductListMapperRow;
import jp.co.skig.officeorder.mapper.row.ProductRankedMapperRow;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class ProductMapperIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ProductMapper productMapper;

    @DynamicPropertySource
    static void configurePostgreSql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_URL"));
        registry.add("spring.datasource.username", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_USERNAME"));
        registry.add("spring.datasource.password", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Test
    @Transactional
    void countAndSelectProductsApplySchemaFiltersAndSorting() {
        OffsetDateTime now = OffsetDateTime.parse("2025-06-01T00:00:00Z");
        long deskId = insertProduct("PG desk integration", "desk", 120000L, 5, true, 3000L, null, null);
        long chairId = insertProduct("PG chair integration", "chair", 20000L, 2, false, 0L, null, null); 
        long expiredId = insertProduct("PG expired integration", "desk", 50000L, 9, false, 0L,
                null, OffsetDateTime.parse("2024-12-31T23:59:59Z"));

        Map<String, Object> params = baseProductParams(now);
        params.put("categoryId", "desk");
        params.put("keywordTokens", List.of("%PG desk%"));
        params.put("sort", "price_asc");
        params.put("limit", 10);
        params.put("offset", 0);

        assertEquals(Long.valueOf(1), productMapper.countProducts(params));
        List<ProductListMapperRow> rows = productMapper.selectProducts(params);
        assertEquals(1, rows.size());
        assertEquals(deskId, rows.get(0).productId());
        assertEquals(new BigDecimal("120000"), rows.get(0).minPrice());
        assertEquals(5, rows.get(0).maxStock());

        params.put("keywordTokens", List.of("%no such product%"));
        assertEquals(Long.valueOf(0), productMapper.countProducts(params));
        assertTrue(productMapper.selectProducts(params).isEmpty());
        assertTrue(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM products WHERE product_id = ?)", Boolean.class, expiredId));
        // The expired row still exists; this assertion is about the sale-period behavior below.
        assertFalse(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM products WHERE product_id = ? AND sale_start_at <= ? AND (sale_end_at IS NULL OR sale_end_at > ?))",
                Boolean.class, expiredId, now, now));
    }

    @Test
    @Transactional
    void selectProductsByIdsColorCodesAndProductDetail() {
        OffsetDateTime now = OffsetDateTime.parse("2025-06-01T00:00:00Z");
        long redId = insertColor("PG Red", "#A10011", 2, true);
        long blueId = insertColor("PG Blue", "#0011A1", 1, true);
        long productId = insertProductWithoutVariant("PG detail integration", "desk", true, 2500L, 44L, null);
        insertVariant(productId, "PG-DTL-001", blueId, 45000L, 7);
        insertVariant(productId, "PG-DTL-002", redId, 50000L, 3);

        assertEquals(1, productMapper.selectProductsByIds(List.of(productId), now).size());
        assertEquals(2, productMapper.selectColorCodes(List.of(productId)).size());
        ProductDetailMapperRow detail = productMapper.selectProductDetail(productId, now);
        assertEquals(productId, detail.productId());
        assertEquals("PG detail integration", detail.productName());
        assertTrue(detail.assemblyAvailable());
        assertEquals(Long.valueOf(44L), detail.variationGroupId());
        assertEquals(2, productMapper.selectProductVariants(productId).size());
    }

    @Test
    @Transactional
    void rankingSeriesRecommendedAndFilterOptionIds() {
        OffsetDateTime now = OffsetDateTime.parse("2025-06-01T00:00:00Z");
        insertMaster("desk_top_shapes", "top_shape_id", "PG Top");
        insertMaster("desk_tastes", "taste_id", "PG Desk Taste");
        insertMaster("chair_functions", "function_id", "PG Function");
        insertMaster("chair_materials", "material_id", "PG Material");
        insertMaster("chair_tastes", "taste_id", "PG Chair Taste");
        insertMaster("storage_usages", "usage_id", "PG Usage");
        insertMaster("storage_tastes", "taste_id", "PG Storage Taste");

        long sourceId = insertProduct("PG source ranking", "desk", 30000L, 4, false, 0L, 77L, null);
        long rankedId = insertProduct("PG ranked product", "chair", 40000L, 6, false, 0L, null, null);
        long recommendedId = insertProduct("PG recommended product", "chair", 35000L, 8, false, 0L, null, null);
        long rankedVariantColor = insertColor("PG Ranked", "#220033", 8, true);
        insertVariant(rankedId, "PG-RANK-001", rankedVariantColor, 40000L, 6);
        long recommendedVariantColor = insertColor("PG Recommended", "#330022", 9, true);
        insertVariant(recommendedId, "PG-REC-001", recommendedVariantColor, 35000L, 8);
        long sourceVariantColor = insertColor("PG Source", "#440011", 10, true);
        insertVariant(sourceId, "PG-SRC-001", sourceVariantColor, 30000L, 4);

        jdbcTemplate.update("INSERT INTO popular_product_rankings (ranking_date, rank, product_id) VALUES (DATE '2025-05-31', 1, ?)",
                rankedId);
        jdbcTemplate.update("INSERT INTO recommended_related_products (recommendation_date, source_product_id, rank, recommended_product_id) VALUES (DATE '2025-05-31', ?, 1, ?)",
                sourceId, recommendedId);

        List<ProductRankedMapperRow> top = productMapper.selectTopRankedProducts(10);
        assertEquals(1, top.size());
        assertEquals(rankedId, top.get(0).productId());
        assertEquals(1, top.get(0).rank());

        assertEquals(1, productMapper.selectSeriesLinks(77L, now).stream()
                .filter(row -> row.productId().equals(sourceId)).count());
        List<ProductRankedMapperRow> recommended = productMapper.selectRecommendedProducts(sourceId, 10);
        assertEquals(1, recommended.size());
        assertEquals(recommendedId, recommended.get(0).productId());

        assertFalse(productMapper.selectActiveColorFilterOptions().stream()
                .noneMatch(row -> row.colorName().equals("PG Ranked")));
        assertFalse(productMapper.selectActiveDeskTopShapeOptions().stream().noneMatch(row -> row.optionId() != null));
        assertFalse(productMapper.selectActiveDeskTasteOptions().stream().noneMatch(row -> row.optionId() != null));
        assertFalse(productMapper.selectActiveChairFunctionOptions().stream().noneMatch(row -> row.optionId() != null));
        assertFalse(productMapper.selectActiveChairMaterialOptions().stream().noneMatch(row -> row.optionId() != null));
        assertFalse(productMapper.selectActiveChairTasteOptions().stream().noneMatch(row -> row.optionId() != null));
        assertFalse(productMapper.selectActiveStorageUsageOptions().stream().noneMatch(row -> row.optionId() != null));
        assertFalse(productMapper.selectActiveStorageTasteOptions().stream().noneMatch(row -> row.optionId() != null));
    }

    @Test
    @Transactional
    void currentTaxRateReturnsTheActiveEffectiveRate() {
        OffsetDateTime now = OffsetDateTime.parse("2025-06-15T12:00:00Z");
        jdbcTemplate.update("""
                INSERT INTO tax_rates (tax_rate_percent, effective_start_at, effective_end_at, is_active)
                VALUES (8.00, TIMESTAMPTZ '2025-01-01 00:00:00+00', TIMESTAMPTZ '2025-06-01 00:00:00+00', TRUE)
                """);
        jdbcTemplate.update("""
                INSERT INTO tax_rates (tax_rate_percent, effective_start_at, effective_end_at, is_active)
                VALUES (10.00, TIMESTAMPTZ '2025-06-01 00:00:00+00', NULL, TRUE)
                """);

        assertEquals(new BigDecimal("10.00"), productMapper.selectCurrentTaxRatePercent(now));
    }

    private Map<String, Object> baseProductParams(OffsetDateTime now) {
        Map<String, Object> params = new HashMap<>();
        params.put("now", now);
        params.put("inStockOnly", false);
        params.put("colorIds", null);
        params.put("priceRanges", null);
        params.put("hasVariantFilter", false);
        params.put("hasDeskFilter", false);
        params.put("hasChairFilter", false);
        params.put("hasStorageFilter", false);
        params.put("keywordTokens", null);
        params.put("categoryId", null);
        params.put("saleStartFrom", null);
        params.put("deskTopShapeIds", null);
        params.put("deskTasteIds", null);
        params.put("deskWidthRanges", null);
        params.put("deskDepthRanges", null);
        params.put("deskHeightRanges", null);
        params.put("chairFunctionIds", null);
        params.put("chairMaterialIds", null);
        params.put("chairTasteIds", null);
        params.put("storageUsageIds", null);
        params.put("storageTasteIds", null);
        params.put("searchDeskTasteIds", null);
        params.put("searchChairTasteIds", null);
        params.put("searchStorageTasteIds", null);
        params.put("sort", "default");
        params.put("limit", 20);
        params.put("offset", 0);
        return params;
    }

    private long insertProduct(String name, String category, long price, int stock, boolean assembly,
                               long assemblyFee, Long variationGroupId, OffsetDateTime saleEnd) {
        long productId = insertProductWithoutVariant(name, category, assembly, assemblyFee, variationGroupId, saleEnd);
        long colorId = insertColor("PG " + name, "#12" + String.format("%04X", productId % 65536), 100, true);
        insertVariant(productId, "PG-P-" + productId, colorId, price, stock);
        return productId;
    }

    private long insertProductWithoutVariant(String name, String category, boolean assembly,
                                             long assemblyFee, Long variationGroupId, OffsetDateTime saleEnd) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO products (product_name, category_id, description, assembly_available, assembly_fee,
                                      has_variation, variation_group_id, variation_name, sale_start_at, sale_end_at)
                VALUES (?, ?, 'integration test', ?, ?, ?, ?, ?, TIMESTAMPTZ '2020-01-01 00:00:00+00', ?)
                RETURNING product_id
                """, Long.class, name, category, assembly, assemblyFee,
                variationGroupId != null, variationGroupId,
                variationGroupId == null ? null : "PG integration series", saleEnd);
    }

    private long insertColor(String name, String code, int sortOrder, boolean active) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO colors (color_name, color_code, swatch_type, sort_order, is_active)
                VALUES (?, ?, 'solid', ?, ?)
                RETURNING color_id
                """, Long.class, name, code, sortOrder, active);
    }

    private void insertVariant(long productId, String code, long colorId, long price, int stock) {
        jdbcTemplate.update("""
                INSERT INTO product_variants (product_id, product_code, color_id, unit_price, stock_quantity)
                VALUES (?, ?, ?, ?, ?)
                """, productId, code, colorId, price, stock);
    }

    private void insertMaster(String tableName, String idColumn, String displayName) {
        jdbcTemplate.update("INSERT INTO " + tableName + " (" + idColumn + ", display_name, sort_order, is_active) "
                + "VALUES (DEFAULT, ?, 1, TRUE)", displayName);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
