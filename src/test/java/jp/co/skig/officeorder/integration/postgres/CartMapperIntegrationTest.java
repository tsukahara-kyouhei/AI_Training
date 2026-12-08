package jp.co.skig.officeorder.integration.postgres;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import jp.co.skig.officeorder.mapper.CartMapper;
import jp.co.skig.officeorder.model.cart.CartProductSnapshot;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class CartMapperIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CartMapper cartMapper;

    @DynamicPropertySource
    static void configurePostgreSql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_URL"));
        registry.add("spring.datasource.username", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_USERNAME"));
        registry.add("spring.datasource.password", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Test
    @Transactional
    void selectCartProductSnapshotsReturnsOnlyRequestedProductsCurrentlyForSale() {
        OffsetDateTime now = OffsetDateTime.parse("2025-03-01T12:00:00Z");
        long productId = insertProduct("Cart item", now.minusDays(2), null, true, 250);
        long availableVariantId = insertVariant(productId, "cart-available", "Navy", "#120001", 1299, 8);
        long otherVariantId = insertVariant(productId, "cart-other", "Gray", "#120002", 1400, 0);
        long futureProductId = insertProduct("Cart future", now.plusDays(1), null, false, 0);
        long futureVariantId = insertVariant(futureProductId, "cart-future", "White", "#120003", 100, 4);
        long endedProductId = insertProduct("Cart ended", now.minusDays(4), now, false, 0);
        long endedVariantId = insertVariant(endedProductId, "cart-ended", "Black", "#120004", 100, 4);

        List<CartProductSnapshot> snapshots = cartMapper.selectCartProductSnapshots(
                List.of(availableVariantId, otherVariantId, futureVariantId, endedVariantId), now);

        assertEquals(2, snapshots.size());
        assertEquals(List.of(availableVariantId, otherVariantId),
                snapshots.stream().map(CartProductSnapshot::productVariantId).sorted().toList());
        CartProductSnapshot snapshot = snapshots.stream()
                .filter(row -> row.productVariantId().equals(availableVariantId))
                .findFirst().orElseThrow();
        assertEquals(productId, snapshot.productId());
        assertEquals("Cart item", snapshot.productName());
        assertEquals("cart-available", snapshot.productCode());
        assertEquals("Navy", snapshot.colorName());
        assertEquals(new BigDecimal("1299"), snapshot.unitPrice());
        assertEquals(8, snapshot.stockQuantity());
        assertEquals(Boolean.TRUE, snapshot.assemblyAvailable());
        assertEquals(new BigDecimal("250"), snapshot.assemblyFee());
    }

    @Test
    @Transactional
    void selectCurrentTaxRatePercentChoosesLatestActiveRateEffectiveAtRequestedTime() {
        OffsetDateTime now = OffsetDateTime.parse("2025-04-15T00:00:00Z");
        insertTaxRate("5.00", now.minusYears(1), now.minusDays(1), true);
        insertTaxRate("8.00", now.minusDays(2), null, true);
        insertTaxRate("10.00", now.minusDays(1), null, false);
        insertTaxRate("12.00", now.plusDays(1), null, true);

        assertEquals(new BigDecimal("8.00"), cartMapper.selectCurrentTaxRatePercent(now));
    }

    private long insertProduct(String name, OffsetDateTime startsAt, OffsetDateTime endsAt,
                               boolean assemblyAvailable, int assemblyFee) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO products (product_name, category_id, assembly_available, assembly_fee, sale_start_at, sale_end_at)
                VALUES (?, 'desk', ?, ?, ?, ?)
                RETURNING product_id
                """, Long.class, name, assemblyAvailable, assemblyFee, startsAt, endsAt);
    }

    private long insertVariant(long productId, String code, String colorName, String colorCode,
                               int unitPrice, int stockQuantity) {
        long colorId = jdbcTemplate.queryForObject("""
                INSERT INTO colors (color_name, color_code) VALUES (?, ?) RETURNING color_id
                """, Long.class, colorName, colorCode);
        return jdbcTemplate.queryForObject("""
                INSERT INTO product_variants (product_id, product_code, color_id, unit_price, stock_quantity)
                VALUES (?, ?, ?, ?, ?)
                RETURNING product_variant_id
                """, Long.class, productId, code, colorId, unitPrice, stockQuantity);
    }

    private void insertTaxRate(String percent, OffsetDateTime start, OffsetDateTime end, boolean active) {
        jdbcTemplate.update("""
                INSERT INTO tax_rates (tax_rate_percent, effective_start_at, effective_end_at, is_active)
                VALUES (?, ?, ?, ?)
                """, new BigDecimal(percent), start, end, active);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
