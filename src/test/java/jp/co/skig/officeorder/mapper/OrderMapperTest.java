package jp.co.skig.officeorder.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jp.co.skig.officeorder.mapper.row.MemberOrderDetailMapperRow;
import jp.co.skig.officeorder.mapper.row.MemberOrderHistoryMapperRow;
import jp.co.skig.officeorder.mapper.row.MemberOrderItemMapperRow;
import jp.co.skig.officeorder.mapper.row.MemberOrderStatusHistoryMapperRow;
import jp.co.skig.officeorder.mapper.row.OrderCompleteMapperRow;
import jp.co.skig.officeorder.mapper.row.OrderReorderItemMapperRow;
import jp.co.skig.officeorder.model.order.CheckoutMemberPrefill;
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
class OrderMapperTest {

    private static final ZoneOffset JST = ZoneOffset.ofHours(9);

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void selectCheckoutMemberPrefill_shouldReturnPrefillForActiveMemberAndNullForWithdrawn() {
        String activeEmail = uniqueEmail("checkout-active");
        Long activeMemberId = insertMember("active", activeEmail, "注文テスト株式会社", "購買部", "0312345678", "0312345679");
        Long withdrawnMemberId = insertMember("withdrawn", uniqueEmail("checkout-withdrawn"), "退会株式会社", "総務部",
                "0399998888", null);

        CheckoutMemberPrefill actual = orderMapper.selectCheckoutMemberPrefill(activeMemberId);

        assertNotNull(actual);
        assertEquals("corporate", actual.personalOrCorporate());
        assertEquals("山田", actual.lastName());
        assertEquals("太郎", actual.firstName());
        assertEquals("ヤマダ", actual.lastNameKana());
        assertEquals("タロウ", actual.firstNameKana());
        assertEquals("注文テスト株式会社", actual.companyName());
        assertEquals("購買部", actual.departmentName());
        assertEquals(activeEmail, actual.email());
        assertEquals("0312345678", actual.daytimePhone());
        assertEquals("0312345679", actual.fax());
        assertEquals("1000001", actual.postalCode());
        assertEquals("東京都", actual.prefecture());
        assertEquals("千代田区", actual.city());
        assertEquals("千代田1-1", actual.addressLine());
        assertEquals(3, actual.deliveryFloor());
        assertTrue(actual.hasElevator());

        assertNull(orderMapper.selectCheckoutMemberPrefill(withdrawnMemberId));
    }

    @Test
    void nextOrderSequence_shouldInsertThenIncrementPerDateUsingMergeFinalTable() {
        LocalDate date1 = LocalDate.of(2099, 3, 1);
        LocalDate date2 = LocalDate.of(2099, 3, 2);

        jdbcTemplate.update(
                "DELETE FROM order_number_counters WHERE order_date IN (?, ?)",
                Date.valueOf(date1),
                Date.valueOf(date2));

        assertEquals(1, orderMapper.nextOrderSequence(date1));
        assertEquals(2, orderMapper.nextOrderSequence(date1));
        assertEquals(3, orderMapper.nextOrderSequence(date1));
        assertEquals(1, orderMapper.nextOrderSequence(date2));
    }

    @Test
    void insertOrder_andSelectOrderComplete_shouldPersistMemberOrderWithCoupon() {
        String email = uniqueEmail("order-member");
        Long memberId = insertMember("active", email, "株式会社オーダー", "経理部", "0311112222", "0311112223");
        String orderNumber = uniqueOrderNumber("M");
        OffsetDateTime orderDatetime = OffsetDateTime.of(2026, 12, 8, 10, 30, 0, 0, JST);

        Map<String, Object> params = buildOrderParams(
                orderNumber,
                orderDatetime,
                "member",
                "corporate",
                memberId,
                "株式会社オーダー",
                "経理部",
                email,
                "0311112223",
                "bank_transfer",
                null,
                "assembly",
                new BigDecimal("1500"),
                new BigDecimal("3000"),
                new BigDecimal("20000"),
                new BigDecimal("2350"),
                new BigDecimal("25850"),
                "WELCOME1000",
                new BigDecimal("1000.00"));

        Long orderId = orderMapper.insertOrder(params);

        assertNotNull(orderId);
        assertTrue(orderId > 0);

        OrderCompleteMapperRow complete = orderMapper.selectOrderCompleteByOrderNumber(orderNumber);
        assertNotNull(complete);
        assertEquals(orderNumber, complete.orderNumber());
        assertEquals("山田", complete.customerLastName());
        assertEquals("太郎", complete.customerFirstName());
        assertEquals(email, complete.customerEmail());
        assertEquals("1000001", complete.shippingPostalCode());
        assertEquals("東京都", complete.shippingPrefecture());
        assertEquals("千代田区", complete.shippingCity());
        assertEquals("千代田1-1", complete.shippingAddressLine());
        assertEquals(3, complete.shippingFloor());
        assertTrue(complete.shippingHasElevator());
        assertEquals("bank_transfer", complete.paymentMethod());
        assertNull(complete.paymentInstruction());
        assertEquals(0, new BigDecimal("20000").compareTo(complete.subtotalAmount()));
        assertEquals(0, new BigDecimal("3000").compareTo(complete.assemblyFeeTotal()));
        assertEquals(0, new BigDecimal("1500").compareTo(complete.shippingFee()));
        assertEquals(0, new BigDecimal("2350").compareTo(complete.taxAmount()));
        assertEquals(0, new BigDecimal("25850").compareTo(complete.totalAmount()));

        Map<String, Object> saved = jdbcTemplate.queryForMap(
                "SELECT order_status, applied_coupon_code, coupon_discount_amount, receipt_issued, note "
                        + "FROM orders WHERE order_id = ?",
                orderId);
        assertEquals("received", saved.get("order_status"));
        assertEquals("WELCOME1000", saved.get("applied_coupon_code"));
        assertEquals(0, new BigDecimal("1000.00").compareTo((BigDecimal) saved.get("coupon_discount_amount")));
        assertEquals(Boolean.FALSE, saved.get("receipt_issued"));
        assertNull(saved.get("note"));

        assertNull(orderMapper.selectOrderCompleteByOrderNumber(uniqueOrderNumber("X")));
    }

    @Test
    void insertOrder_shouldPersistGuestConvenienceStoreOrderWithPaymentInstruction() {
        String email = uniqueEmail("order-guest");
        String orderNumber = uniqueOrderNumber("G");
        OffsetDateTime orderDatetime = OffsetDateTime.of(2026, 12, 8, 11, 0, 0, 0, JST);
        String paymentJson = "{\"store\":\"seven_eleven\",\"paymentCode\":\"1234567890123\"}";

        Map<String, Object> params = buildOrderParams(
                orderNumber,
                orderDatetime,
                "guest",
                "personal",
                null,
                null,
                null,
                email,
                null,
                "convenience_store",
                paymentJson,
                "normal",
                new BigDecimal("800"),
                BigDecimal.ZERO,
                new BigDecimal("10000"),
                new BigDecimal("1080"),
                new BigDecimal("11880"),
                null,
                BigDecimal.ZERO);

        Long orderId = orderMapper.insertOrder(params);

        assertNotNull(orderId);
        assertTrue(orderId > 0);

        OrderCompleteMapperRow complete = orderMapper.selectOrderCompleteByOrderNumber(orderNumber);
        assertNotNull(complete);
        assertEquals("convenience_store", complete.paymentMethod());
        assertNotNull(complete.paymentInstruction());
        assertTrue(complete.paymentInstruction().toString().contains("1234567890123"));
    }

    @Test
    void countMemberOrders_andSelectMemberOrders_shouldPaginateInDescOrderWithTieBreaker() {
        Long memberId = insertMember("active", uniqueEmail("history-target"), null, null, "0322223333", null);
        Long otherMemberId = insertMember("active", uniqueEmail("history-other"), null, null, "0322224444", null);

        OffsetDateTime t1 = OffsetDateTime.of(2026, 12, 1, 10, 0, 0, 0, JST);
        OffsetDateTime t2 = OffsetDateTime.of(2026, 12, 5, 10, 0, 0, 0, JST);

        String orderNumOld = uniqueOrderNumber("H1");
        String orderNumSameTimeFirst = uniqueOrderNumber("H2");
        String orderNumSameTimeSecond = uniqueOrderNumber("H3");

        orderMapper.insertOrder(buildSimpleMemberOrder(orderNumOld, t1, memberId, new BigDecimal("11000")));
        orderMapper.insertOrder(buildSimpleMemberOrder(orderNumSameTimeFirst, t2, memberId, new BigDecimal("22000")));
        orderMapper.insertOrder(buildSimpleMemberOrder(orderNumSameTimeSecond, t2, memberId, new BigDecimal("33000")));
        // 別会員の注文（対象外）
        orderMapper.insertOrder(buildSimpleMemberOrder(uniqueOrderNumber("HO"), t2.plusDays(1), otherMemberId,
                new BigDecimal("99000")));

        assertEquals(3L, orderMapper.countMemberOrders(memberId));
        assertEquals(1L, orderMapper.countMemberOrders(otherMemberId));

        // 1ページ目（offset=0, limit=2）：同一日時は order_id DESC で後登録が先頭
        List<MemberOrderHistoryMapperRow> page1 = orderMapper.selectMemberOrders(memberId, 2, 0);
        assertEquals(2, page1.size());
        assertEquals(orderNumSameTimeSecond, page1.get(0).orderNumber());
        assertEquals(0, new BigDecimal("33000").compareTo(page1.get(0).totalAmount()));
        assertEquals("received", page1.get(0).orderStatus());
        assertNotNull(page1.get(0).orderDatetime());

        assertEquals(orderNumSameTimeFirst, page1.get(1).orderNumber());
        assertEquals(0, new BigDecimal("22000").compareTo(page1.get(1).totalAmount()));

        // 2ページ目（offset=2, limit=2）
        List<MemberOrderHistoryMapperRow> page2 = orderMapper.selectMemberOrders(memberId, 2, 2);
        assertEquals(1, page2.size());
        assertEquals(orderNumOld, page2.get(0).orderNumber());
    }

    @Test
    void selectMemberOrderDetail_items_andStatusHistories_shouldReturnDataOnlyForOwner() {
        Long memberId = insertMember("active", uniqueEmail("detail-owner"), null, null, "0333334444", null);
        Long otherMemberId = insertMember("active", uniqueEmail("detail-other"), null, null, "0333335555", null);
        String orderNumber = uniqueOrderNumber("DT");
        OffsetDateTime orderDatetime = OffsetDateTime.of(2026, 12, 8, 9, 0, 0, 0, JST);

        Long orderId = orderMapper.insertOrder(buildOrderParams(
                orderNumber,
                orderDatetime,
                "member",
                "personal",
                memberId,
                null,
                null,
                "detail-owner@example.com",
                null,
                "cash_on_delivery",
                null,
                "assembly",
                new BigDecimal("1000"),
                new BigDecimal("2000"),
                new BigDecimal("15000"),
                new BigDecimal("1800"),
                new BigDecimal("19800"),
                null,
                BigDecimal.ZERO));

        // 明細2件登録
        String code1 = uniqueCode("ITM1");
        String code2 = uniqueCode("ITM2");
        assertEquals(1, orderMapper.insertOrderItem(buildOrderItemParams(
                orderId, code1, "オフィスデスク", "ホワイト", new BigDecimal("10000"), 1,
                new BigDecimal("10000"), new BigDecimal("1000"), new BigDecimal("11000"), true,
                new BigDecimal("2000"))));
        assertEquals(1, orderMapper.insertOrderItem(buildOrderItemParams(
                orderId, code2, "デスクマット", "クリア", new BigDecimal("2500"), 2,
                new BigDecimal("5000"), new BigDecimal("500"), new BigDecimal("5500"), false, BigDecimal.ZERO)));

        // ステータス履歴2件登録（insertOrderStatusHistory の検証）
        assertEquals(1,
                orderMapper.insertOrderStatusHistory(buildStatusHistoryParams(orderId, "received", "order-web")));
        assertEquals(1,
                orderMapper.insertOrderStatusHistory(buildStatusHistoryParams(orderId, "processing", "order-batch")));

        // 注文詳細ヘッダ検証
        MemberOrderDetailMapperRow detail = orderMapper.selectMemberOrderDetail(memberId, orderNumber);
        assertNotNull(detail);
        assertEquals(orderNumber, detail.orderNumber());
        assertNotNull(detail.orderDatetime());
        assertEquals("received", detail.orderStatus());
        assertEquals(0, new BigDecimal("15000").compareTo(detail.subtotalAmount()));
        assertEquals(0, new BigDecimal("2000").compareTo(detail.assemblyFeeTotal()));
        assertEquals(0, new BigDecimal("1000").compareTo(detail.shippingFee()));
        assertEquals(0, new BigDecimal("1800").compareTo(detail.taxAmount()));
        assertEquals(0, new BigDecimal("19800").compareTo(detail.totalAmount()));
        assertNull(orderMapper.selectMemberOrderDetail(otherMemberId, orderNumber));

        // 注文明細一覧検証（order_item_id ASC）
        List<MemberOrderItemMapperRow> items = orderMapper.selectMemberOrderItems(memberId, orderNumber);
        assertEquals(2, items.size());
        assertEquals(code1, items.get(0).productCode());
        assertEquals("オフィスデスク", items.get(0).productName());
        assertEquals("ホワイト", items.get(0).colorName());
        assertEquals(0, new BigDecimal("10000").compareTo(items.get(0).unitPrice()));
        assertEquals(0, new BigDecimal("2000").compareTo(items.get(0).assemblyFee()));
        assertEquals(1, items.get(0).quantity());
        assertEquals(0, new BigDecimal("10000").compareTo(items.get(0).lineSubtotal()));

        assertEquals(code2, items.get(1).productCode());
        assertEquals(2, items.get(1).quantity());
        assertTrue(orderMapper.selectMemberOrderItems(otherMemberId, orderNumber).isEmpty());

        // ステータス履歴一覧検証（changed_at ASC, order_status_history_id ASC）
        List<MemberOrderStatusHistoryMapperRow> histories = orderMapper.selectMemberOrderStatusHistories(memberId,
                orderNumber);
        assertEquals(2, histories.size());
        assertEquals("received", histories.get(0).status());
        assertNotNull(histories.get(0).changedAt());
        assertEquals("processing", histories.get(1).status());
        assertNotNull(histories.get(1).changedAt());
        assertTrue(orderMapper.selectMemberOrderStatusHistories(otherMemberId, orderNumber).isEmpty());
    }

    @Test
    void selectMemberReorderItems_shouldLeftJoinCurrentVariantsAndKeepDiscontinuedItems() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        Long memberId = insertMember("active", uniqueEmail("reorder"), null, null, "0344445555", null);
        Long colorId = insertColor("再購入色");
        Long productId = insertProduct("再購入対象チェア", now.minusDays(10));
        String activeCode = uniqueCode("ACT");
        Long variantId = insertVariant(productId, activeCode, colorId);
        String discontinuedCode = uniqueCode("DIS");

        String orderNumber = uniqueOrderNumber("RO");
        Long orderId = orderMapper
                .insertOrder(buildSimpleMemberOrder(orderNumber, now, memberId, new BigDecimal("33000")));

        // 現行バリアントありの明細
        orderMapper.insertOrderItem(buildOrderItemParams(
                orderId, activeCode, "再購入対象チェア", "再購入色", new BigDecimal("12000"), 2,
                new BigDecimal("24000"), new BigDecimal("2400"), new BigDecimal("26400"), true,
                new BigDecimal("1500")));
        // 廃番などで product_variants に存在しない明細（LEFT JOIN で productVariantId = null）
        orderMapper.insertOrderItem(buildOrderItemParams(
                orderId, discontinuedCode, "廃番チェア", "ブラック", new BigDecimal("6000"), 1,
                new BigDecimal("6000"), new BigDecimal("600"), new BigDecimal("6600"), false, BigDecimal.ZERO));

        List<OrderReorderItemMapperRow> reorderItems = orderMapper.selectMemberReorderItems(memberId, orderNumber);

        assertEquals(2, reorderItems.size());
        assertEquals(variantId, reorderItems.get(0).productVariantId());
        assertEquals(activeCode, reorderItems.get(0).productCode());
        assertEquals(2, reorderItems.get(0).quantity());
        assertTrue(reorderItems.get(0).assemblyAvailable());
        assertEquals(0, new BigDecimal("1500").compareTo(reorderItems.get(0).assemblyFee()));

        assertNull(reorderItems.get(1).productVariantId());
        assertEquals(discontinuedCode, reorderItems.get(1).productCode());
        assertEquals(1, reorderItems.get(1).quantity());
        assertFalse(reorderItems.get(1).assemblyAvailable());
        assertEquals(0, BigDecimal.ZERO.compareTo(reorderItems.get(1).assemblyFee()));
    }

    @Test
    void selectCurrentTaxRatePercent_shouldReturnLatestActiveRateOrNull() {
        jdbcTemplate.update("DELETE FROM tax_rates");

        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        insertTaxRate(new BigDecimal("8.00"), now.minusYears(3), null, true);
        insertTaxRate(new BigDecimal("10.00"), now.minusMonths(2), now.plusMonths(6), true);
        insertTaxRate(new BigDecimal("12.00"), now.minusDays(1), null, false);
        insertTaxRate(new BigDecimal("15.00"), now.plusDays(1), null, true);

        BigDecimal rate = orderMapper.selectCurrentTaxRatePercent(now);
        assertNotNull(rate);
        assertEquals(0, new BigDecimal("10.00").compareTo(rate));

        jdbcTemplate.update("DELETE FROM tax_rates");
        assertNull(orderMapper.selectCurrentTaxRatePercent(now));
    }

    @Test
    void countMemberPurchasedProduct_shouldCountOnlyMatchingMemberAndProduct() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        Long memberId = insertMember("active", uniqueEmail("purchase-member"), null, null, "0355556666", null);
        Long otherMemberId = insertMember("active", uniqueEmail("purchase-other"), null, null, "0355557777", null);

        Long color1 = insertColor("購入判定色1");
        Long color2 = insertColor("購入判定色2");
        Long targetProductId = insertProduct("購入対象商品", now.minusDays(10));
        Long otherProductId = insertProduct("未購入商品", now.minusDays(10));

        String targetCode1 = uniqueCode("TP1");
        String targetCode2 = uniqueCode("TP2");
        String otherCode = uniqueCode("OP1");
        insertVariant(targetProductId, targetCode1, color1);
        insertVariant(targetProductId, targetCode2, color2);
        insertVariant(otherProductId, otherCode, color1);

        // 対象会員が対象商品を色違いで2明細購入（別注文含む）
        Long order1 = orderMapper.insertOrder(
                buildSimpleMemberOrder(uniqueOrderNumber("P1"), now.minusDays(2), memberId, new BigDecimal("11000")));
        orderMapper.insertOrderItem(buildOrderItemParams(
                order1, targetCode1, "購入対象商品", "購入判定色1", new BigDecimal("10000"), 1,
                new BigDecimal("10000"), new BigDecimal("1000"), new BigDecimal("11000"), false, BigDecimal.ZERO));
        Long order2 = orderMapper.insertOrder(
                buildSimpleMemberOrder(uniqueOrderNumber("P2"), now.minusDays(1), memberId, new BigDecimal("11000")));
        orderMapper.insertOrderItem(buildOrderItemParams(
                order2, targetCode2, "購入対象商品", "購入判定色2", new BigDecimal("10000"), 1,
                new BigDecimal("10000"), new BigDecimal("1000"), new BigDecimal("11000"), false, BigDecimal.ZERO));

        // 別会員が対象商品・別商品を購入（カウントに含まれないべき）
        Long otherOrder = orderMapper.insertOrder(
                buildSimpleMemberOrder(uniqueOrderNumber("P3"), now, otherMemberId, new BigDecimal("11000")));
        orderMapper.insertOrderItem(buildOrderItemParams(
                otherOrder, targetCode1, "購入対象商品", "購入判定色1", new BigDecimal("10000"), 1,
                new BigDecimal("10000"), new BigDecimal("1000"), new BigDecimal("11000"), false, BigDecimal.ZERO));
        orderMapper.insertOrderItem(buildOrderItemParams(
                otherOrder, otherCode, "未購入商品", "購入判定色1", new BigDecimal("10000"), 1,
                new BigDecimal("10000"), new BigDecimal("1000"), new BigDecimal("11000"), false, BigDecimal.ZERO));

        assertEquals(2L, orderMapper.countMemberPurchasedProduct(memberId, targetProductId));
        assertEquals(0L, orderMapper.countMemberPurchasedProduct(memberId, otherProductId));
        assertEquals(1L, orderMapper.countMemberPurchasedProduct(otherMemberId, targetProductId));
    }

    private Map<String, Object> buildSimpleMemberOrder(
            String orderNumber,
            OffsetDateTime orderDatetime,
            Long memberId,
            BigDecimal totalAmount) {
        return buildOrderParams(
                orderNumber,
                orderDatetime,
                "member",
                "personal",
                memberId,
                null,
                null,
                "member-order@example.com",
                null,
                "bank_transfer",
                null,
                "normal",
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                totalAmount,
                BigDecimal.ZERO,
                totalAmount,
                null,
                BigDecimal.ZERO);
    }

    private Map<String, Object> buildOrderParams(
            String orderNumber,
            OffsetDateTime orderDatetime,
            String customerType,
            String personalOrCorporate,
            Long memberId,
            String companyName,
            String departmentName,
            String customerEmail,
            String shippingFax,
            String paymentMethod,
            String paymentInstructionJson,
            String shippingMethod,
            BigDecimal shippingFee,
            BigDecimal assemblyFeeTotal,
            BigDecimal subtotalAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            String appliedCouponCode,
            BigDecimal couponDiscountAmount) {
        Map<String, Object> params = new HashMap<>();
        params.put("orderNumber", orderNumber);
        params.put("orderDatetime", orderDatetime);
        params.put("customerType", customerType);
        params.put("personalOrCorporate", personalOrCorporate);
        params.put("memberId", memberId);
        params.put("customerLastName", "山田");
        params.put("customerFirstName", "太郎");
        params.put("customerLastNameKana", "ヤマダ");
        params.put("customerFirstNameKana", "タロウ");
        params.put("companyName", companyName);
        params.put("departmentName", departmentName);
        params.put("customerEmail", customerEmail);
        params.put("daytimePhone", "0312345678");
        params.put("shippingFax", shippingFax);
        params.put("shippingPostalCode", "1000001");
        params.put("shippingPrefecture", "東京都");
        params.put("shippingCity", "千代田区");
        params.put("shippingAddressLine", "千代田1-1");
        params.put("shippingFloor", 3);
        params.put("shippingHasElevator", true);
        params.put("paymentMethod", paymentMethod);
        params.put("paymentInstructionJson", paymentInstructionJson);
        params.put("shippingMethod", shippingMethod);
        params.put("shippingFee", shippingFee);
        params.put("assemblyFeeTotal", assemblyFeeTotal);
        params.put("subtotalAmount", subtotalAmount);
        params.put("taxAmount", taxAmount);
        params.put("totalAmount", totalAmount);
        params.put("appliedCouponCode", appliedCouponCode);
        params.put("couponDiscountAmount", couponDiscountAmount);
        return params;
    }

    private Map<String, Object> buildOrderItemParams(
            Long orderId,
            String productCode,
            String productName,
            String colorName,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal lineSubtotal,
            BigDecimal lineTaxAmount,
            BigDecimal lineTotalAmount,
            boolean assemblyAvailable,
            BigDecimal assemblyFee) {
        Map<String, Object> params = new HashMap<>();
        params.put("orderId", orderId);
        params.put("productCode", productCode);
        params.put("productName", productName);
        params.put("colorName", colorName);
        params.put("unitPrice", unitPrice);
        params.put("quantity", quantity);
        params.put("lineSubtotal", lineSubtotal);
        params.put("lineTaxAmount", lineTaxAmount);
        params.put("lineTotalAmount", lineTotalAmount);
        params.put("assemblyAvailable", assemblyAvailable);
        params.put("assemblyFee", assemblyFee);
        return params;
    }

    private Map<String, Object> buildStatusHistoryParams(Long orderId, String status, String changedBySystem) {
        Map<String, Object> params = new HashMap<>();
        params.put("orderId", orderId);
        params.put("status", status);
        params.put("changedBySystem", changedBySystem);
        return params;
    }

    private Long insertMember(
            String status,
            String email,
            String companyName,
            String departmentName,
            String daytimePhone,
            String fax) {
        String personalOrCorporate = companyName != null ? "corporate" : "personal";
        Timestamp withdrawnAt = "withdrawn".equals(status) ? Db2TestTimestamps.toUtcTimestamp(Instant.now()) : null;
        String sql = """
                SELECT member_id
                FROM FINAL TABLE (
                    INSERT INTO members (
                        personal_or_corporate,
                        last_name,
                        first_name,
                        last_name_kana,
                        first_name_kana,
                        company_name,
                        department_name,
                        email,
                        gender,
                        anniversary_date,
                        password_hash,
                        newsletter_opt_in,
                        postal_code,
                        prefecture,
                        city,
                        address_line,
                        delivery_floor,
                        has_elevator,
                        daytime_phone,
                        fax,
                        member_status,
                        withdrawn_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, personalOrCorporate),
                new SqlParameterValue(Types.VARCHAR, "山田"),
                new SqlParameterValue(Types.VARCHAR, "太郎"),
                new SqlParameterValue(Types.VARCHAR, "ヤマダ"),
                new SqlParameterValue(Types.VARCHAR, "タロウ"),
                new SqlParameterValue(Types.VARCHAR, companyName),
                new SqlParameterValue(Types.VARCHAR, departmentName),
                new SqlParameterValue(Types.VARCHAR, email),
                new SqlParameterValue(Types.VARCHAR, "male"),
                new SqlParameterValue(Types.DATE, Date.valueOf(LocalDate.of(1990, 1, 15))),
                new SqlParameterValue(Types.VARCHAR, "{bcrypt}dummy-password-hash"),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.CHAR, "1000001"),
                new SqlParameterValue(Types.VARCHAR, "東京都"),
                new SqlParameterValue(Types.VARCHAR, "千代田区"),
                new SqlParameterValue(Types.VARCHAR, "千代田1-1"),
                new SqlParameterValue(Types.INTEGER, 3),
                new SqlParameterValue(Types.BOOLEAN, true),
                new SqlParameterValue(Types.VARCHAR, daytimePhone),
                new SqlParameterValue(Types.VARCHAR, fax),
                new SqlParameterValue(Types.VARCHAR, status),
                new SqlParameterValue(Types.TIMESTAMP, withdrawnAt));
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

    private Long insertProduct(String productName, OffsetDateTime saleStartAt) {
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
                new SqlParameterValue(Types.VARCHAR, "chair"),
                new SqlParameterValue(Types.VARCHAR, "注文テスト用商品"),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.DECIMAL, BigDecimal.ZERO),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.BIGINT, null),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.TIMESTAMP, Db2TestTimestamps.toUtcTimestamp(saleStartAt)),
                new SqlParameterValue(Types.TIMESTAMP, null));
    }

    private Long insertVariant(Long productId, String productCode, Long colorId) {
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
                new SqlParameterValue(Types.DECIMAL, new BigDecimal("12000")),
                new SqlParameterValue(Types.INTEGER, 20));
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
                new SqlParameterValue(Types.TIMESTAMP, Db2TestTimestamps.toUtcTimestamp(effectiveStartAt)),
                new SqlParameterValue(Types.TIMESTAMP,
                        effectiveEndAt == null ? null : Db2TestTimestamps.toUtcTimestamp(effectiveEndAt)),
                new SqlParameterValue(Types.BOOLEAN, isActive));
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.com";
    }

    private static String uniqueOrderNumber(String prefix) {
        return "ORD" + prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }

    private static String uniqueCode(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }
}