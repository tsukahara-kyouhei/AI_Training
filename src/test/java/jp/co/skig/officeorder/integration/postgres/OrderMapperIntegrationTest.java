package jp.co.skig.officeorder.integration.postgres;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jp.co.skig.officeorder.mapper.OrderMapper;
import jp.co.skig.officeorder.model.order.CheckoutMemberPrefill;
import org.mybatis.spring.SqlSessionTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class OrderMapperIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private SqlSessionTemplate sqlSessionTemplate;

    @DynamicPropertySource
    static void configurePostgreSql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_URL"));
        registry.add("spring.datasource.username", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_USERNAME"));
        registry.add("spring.datasource.password", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Test
    @Transactional
    void checkoutPrefillSequenceAndInsertOrderFlow() {
        long memberId = insertMember("PG order prefill", "active");
        CheckoutMemberPrefill prefill = orderMapper.selectCheckoutMemberPrefill(memberId);
        assertNotNull(prefill);
        assertEquals("personal", prefill.personalOrCorporate());
        assertEquals("PG Order", prefill.lastName());
        assertEquals("Tokyo", prefill.prefecture());

        LocalDate date = LocalDate.parse("2025-06-10");
        assertEquals(Integer.valueOf(1), orderMapper.nextOrderSequence(date));
        sqlSessionTemplate.clearCache();
        assertEquals(Integer.valueOf(2), orderMapper.nextOrderSequence(date));

        Map<String, Object> params = baseOrderParams(memberId);
        params.put("orderNumber", "PG-ORDER-INSERT-001");
        params.put("orderDatetime", OffsetDateTime.parse("2025-06-10T12:00:00Z"));
        Long orderId = orderMapper.insertOrder(params);
        assertNotNull(orderId);

        params.put("orderId", orderId);
        params.put("productCode", "PG-ITEM-001");
        params.put("productName", "PG inserted item");
        params.put("colorName", "Blue");
        params.put("unitPrice", new BigDecimal("10000"));
        params.put("quantity", 2);
        params.put("lineSubtotal", new BigDecimal("20000"));
        params.put("lineTaxAmount", new BigDecimal("2000"));
        params.put("lineTotalAmount", new BigDecimal("22000"));
        params.put("assemblyAvailable", true);
        params.put("assemblyFee", new BigDecimal("3000"));
        assertEquals(1, orderMapper.insertOrderItem(params));

        params.put("status", "received");
        params.put("changedBySystem", "integration-test");
        assertEquals(1, orderMapper.insertOrderStatusHistory(params));

        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM orders WHERE order_id = ?", Integer.class, orderId));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM order_items WHERE order_id = ?", Integer.class, orderId));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM order_status_histories WHERE order_id = ?", Integer.class, orderId));
    }

    @Test
    @Transactional
    void orderReadQueriesReturnFixtureDataAndPaginationCounts() {
        long memberId = insertMember("PG order reads", "active");
        long otherMemberId = insertMember("PG other order reads", "active");
        long productId = insertProductAndVariant("PG-READ-001", "PG read product");
        long colorVariantId = jdbcTemplate.queryForObject(
                "SELECT product_variant_id FROM product_variants WHERE product_code = 'PG-READ-001'", Long.class);

        long orderId = insertOrder(memberId, "PG-READ-ORDER-001", "2025-05-01T12:00:00Z");
        insertOrderItem(orderId, "PG-READ-001", "PG read product", "Blue", 2, true, new BigDecimal("3000"));
        insertStatus(orderId, "received", "2025-05-01T12:00:00Z");
        insertStatus(orderId, "processing", "2025-05-02T12:00:00Z");

        long secondOrderId = insertOrder(memberId, "PG-READ-ORDER-002", "2025-05-03T12:00:00Z");
        insertOrderItem(secondOrderId, "PG-READ-001", "PG read product", "Blue", 1, false, new BigDecimal("0"));
        insertStatus(secondOrderId, "received", "2025-05-03T12:00:00Z");
        insertOrder(otherMemberId, "PG-OTHER-ORDER-001", "2025-05-04T12:00:00Z");

        assertEquals(Long.valueOf(2), orderMapper.countMemberOrders(memberId));
        assertEquals(1, orderMapper.selectMemberOrders(memberId, 1, 0).size());
        assertEquals(1, orderMapper.selectMemberOrders(memberId, 1, 1).size());

        var detail = orderMapper.selectMemberOrderDetail(memberId, "PG-READ-ORDER-001");
        assertNotNull(detail);
        assertEquals("PG-READ-ORDER-001", detail.orderNumber());
        assertEquals("received", detail.orderStatus());
        assertEquals(new BigDecimal("10000"), detail.subtotalAmount());

        var complete = orderMapper.selectOrderCompleteByOrderNumber("PG-READ-ORDER-001");
        assertNotNull(complete);
        assertEquals("PG Order", complete.customerLastName());
        assertEquals("bank_transfer", complete.paymentMethod());
        assertEquals(new BigDecimal("10000"), complete.subtotalAmount());

        var statuses = orderMapper.selectMemberOrderStatusHistories(memberId, "PG-READ-ORDER-001");
        assertEquals(2, statuses.size());
        assertEquals("received", statuses.get(0).status());
        assertEquals("processing", statuses.get(1).status());

        var items = orderMapper.selectMemberOrderItems(memberId, "PG-READ-ORDER-001");
        assertEquals(1, items.size());
        assertEquals("PG-READ-001", items.get(0).productCode());
        assertEquals(Integer.valueOf(2), items.get(0).quantity());

        var reorder = orderMapper.selectMemberReorderItems(memberId, "PG-READ-ORDER-001");
        assertEquals(1, reorder.size());
        assertEquals(colorVariantId, reorder.get(0).productVariantId());
        assertEquals("PG-READ-001", reorder.get(0).productCode());

        assertEquals(Long.valueOf(2), orderMapper.countMemberPurchasedProduct(memberId, productId));
        assertEquals(Long.valueOf(0), orderMapper.countMemberPurchasedProduct(otherMemberId, productId));
    }

    @Test
    @Transactional
    void currentTaxRateReturnsEffectiveRate() {
        OffsetDateTime now = OffsetDateTime.parse("2025-06-15T12:00:00Z");
        jdbcTemplate.update("""
                INSERT INTO tax_rates (tax_rate_percent, effective_start_at, effective_end_at, is_active)
                VALUES (8.00, TIMESTAMPTZ '2025-01-01 00:00:00+00', TIMESTAMPTZ '2025-06-01 00:00:00+00', TRUE)
                """);
        jdbcTemplate.update("""
                INSERT INTO tax_rates (tax_rate_percent, effective_start_at, effective_end_at, is_active)
                VALUES (10.00, TIMESTAMPTZ '2025-06-01 00:00:00+00', NULL, TRUE)
                """);
        assertEquals(new BigDecimal("10.00"), orderMapper.selectCurrentTaxRatePercent(now));
    }

    private Map<String, Object> baseOrderParams(long memberId) {
        Map<String, Object> params = new HashMap<>();
        params.put("memberId", memberId);
        params.put("customerType", "member");
        params.put("personalOrCorporate", "personal");
        params.put("customerLastName", "PG Order");
        params.put("customerFirstName", "Read");
        params.put("customerLastNameKana", "ピージー");
        params.put("customerFirstNameKana", "オーダー");
        params.put("companyName", null);
        params.put("departmentName", null);
        params.put("customerEmail", "pg-order-integration@example.invalid");
        params.put("daytimePhone", "0312345678");
        params.put("shippingFax", null);
        params.put("shippingPostalCode", "1000001");
        params.put("shippingPrefecture", "Tokyo");
        params.put("shippingCity", "Chiyoda");
        params.put("shippingAddressLine", "1-1");
        params.put("shippingFloor", 0);
        params.put("shippingHasElevator", false);
        params.put("paymentMethod", "bank_transfer");
        params.put("paymentInstructionJson", null);
        params.put("shippingMethod", "normal");
        params.put("shippingFee", new BigDecimal("500"));
        params.put("assemblyFeeTotal", new BigDecimal("3000"));
        params.put("subtotalAmount", new BigDecimal("10000"));
        params.put("taxAmount", new BigDecimal("1000"));
        params.put("totalAmount", new BigDecimal("13500"));
        params.put("appliedCouponCode", null);
        params.put("couponDiscountAmount", new BigDecimal("0"));
        return params;
    }

    private long insertMember(String key, String status) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO members (
                    personal_or_corporate, last_name, first_name, last_name_kana, first_name_kana,
                    email, gender, anniversary_date, password_hash, postal_code, prefecture,
                    city, address_line, delivery_floor, has_elevator, daytime_phone, member_status
                ) VALUES (
                    'personal', 'PG Order', 'Read', 'ピージー', 'オーダー', ?, 'no_answer',
                    DATE '2000-01-01', 'integration-test-hash', '1000001', 'Tokyo',
                    'Chiyoda', '1-1', 0, FALSE, '0312345678', ?
                ) RETURNING member_id
                """, Long.class, key.replace(" ", "-") + "@order-test.invalid", status);
    }

    private long insertProductAndVariant(String code, String name) {
        long colorId = jdbcTemplate.queryForObject("""
                INSERT INTO colors (color_name, color_code, sort_order, is_active)
                VALUES ('PG Order Blue', '#1234AB', 1, TRUE)
                ON CONFLICT (color_name) DO UPDATE SET color_name = EXCLUDED.color_name
                RETURNING color_id
                """, Long.class);
        long productId = jdbcTemplate.queryForObject("""
                INSERT INTO products (product_name, category_id, assembly_available, assembly_fee,
                                      has_variation, sale_start_at)
                VALUES (?, 'desk', TRUE, 3000, FALSE, TIMESTAMPTZ '2020-01-01 00:00:00+00')
                RETURNING product_id
                """, Long.class, name);
        jdbcTemplate.update("""
                INSERT INTO product_variants (product_id, product_code, color_id, unit_price, stock_quantity)
                VALUES (?, ?, ?, 10000, 20)
                """, productId, code, colorId);
        return productId;
    }

    private long insertOrder(long memberId, String orderNumber, String datetime) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO orders (
                    order_number, order_datetime, order_status, customer_type, personal_or_corporate, member_id,
                    customer_last_name, customer_first_name, customer_last_name_kana, customer_first_name_kana,
                    customer_email, daytime_phone, shipping_postal_code, shipping_prefecture, shipping_city,
                    shipping_address_line, shipping_floor, shipping_has_elevator, payment_method,
                    shipping_method, shipping_fee, assembly_fee_total, subtotal_amount, tax_amount, total_amount
                ) VALUES (
                    ?, ?::timestamptz, 'received', 'member', 'personal', ?,
                    'PG Order', 'Read', 'ピージー', 'オーダー',
                    'pg-order-read@example.invalid', '0312345678', '1000001', 'Tokyo', 'Chiyoda',
                    '1-1', 0, FALSE, 'bank_transfer',
                    'normal', 500, 3000, 10000, 1000, 13500
                ) RETURNING order_id
                """, Long.class, orderNumber, datetime, memberId);
    }

    private void insertOrderItem(long orderId, String code, String name, String color,
                                 int quantity, boolean assembly, BigDecimal assemblyFee) {
        jdbcTemplate.update("""
                INSERT INTO order_items (
                    order_id, product_code, product_name, color_name, unit_price, quantity,
                    line_subtotal, line_tax_amount, line_total_amount, assembly_available, assembly_fee
                ) VALUES (?, ?, ?, ?, 10000, ?, 10000, 1000, 11000, ?, ?)
                """, orderId, code, name, color, quantity, assembly, assemblyFee);
    }

    private void insertStatus(long orderId, String status, String datetime) {
        jdbcTemplate.update("""
                INSERT INTO order_status_histories (order_id, status, changed_by_system, changed_at)
                VALUES (?, ?, 'integration-test', ?::timestamptz)
                """, orderId, status, datetime);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
