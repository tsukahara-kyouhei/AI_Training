package jp.co.skig.officeorder.mapper;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import jp.co.skig.officeorder.model.coupon.Coupon;
import jp.co.skig.officeorder.model.coupon.MemberCouponUsage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Db2MapperTest
class CouponMapperTest {

    @Autowired
    private CouponMapper couponMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void findByCode_shouldReturnCouponWhenCodeExists() {
        String code = uniqueCouponCode("FIXED");
        LocalDateTime validFrom = LocalDateTime.of(2026, 12, 1, 0, 0, 0);
        LocalDateTime validTo = LocalDateTime.of(2026, 12, 31, 23, 59, 59);
        Long couponId = insertCoupon(
                code,
                "FIXED",
                new BigDecimal("1000.00"),
                validFrom,
                validTo,
                new BigDecimal("5000.00"),
                3,
                true);

        Coupon actual = couponMapper.findByCode(code);

        assertNotNull(actual);
        assertEquals(couponId, actual.getCouponId());
        assertEquals(code, actual.getCouponCode());
        assertEquals(Coupon.DiscountType.FIXED, actual.getDiscountType());
        assertEquals(1000.0, actual.getDiscountValue());
        assertEquals(validFrom, actual.getValidFrom());
        assertEquals(validTo, actual.getValidTo());
        assertEquals(5000.0, actual.getMinPurchaseAmount());
        assertEquals(3, actual.getUsageLimit());
        assertTrue(actual.getIsActive());
        assertNotNull(actual.getCreatedAt());
        assertNotNull(actual.getUpdatedAt());
    }

    @Test
    void findByCode_shouldReturnNullWhenCodeDoesNotExist() {
        Coupon actual = couponMapper.findByCode(uniqueCouponCode("MISSING"));

        assertNull(actual);
    }

    @Test
    void countUsage_shouldReturnZeroWhenNoUsageExists() {
        Long couponId = insertCoupon(
                uniqueCouponCode("UNUSED"),
                "PERCENT",
                new BigDecimal("10.00"),
                LocalDateTime.of(2026, 12, 1, 0, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59, 59),
                BigDecimal.ZERO,
                1,
                true);

        int count = couponMapper.countUsage(990001L, couponId);

        assertEquals(0, count);
    }

    @Test
    void insertUsage_andCountUsage_shouldPersistAndAggregateByMemberAndCoupon() {
        Long couponId = insertCoupon(
                uniqueCouponCode("USE"),
                "FIXED",
                new BigDecimal("500.00"),
                LocalDateTime.of(2026, 12, 1, 0, 0, 0),
                LocalDateTime.of(2026, 12, 31, 23, 59, 59),
                BigDecimal.ZERO,
                5,
                true);
        long targetMemberId = 990011L;
        long otherMemberId = 990012L;

        MemberCouponUsage targetUsage = new MemberCouponUsage();
        targetUsage.setMemberId(targetMemberId);
        targetUsage.setCouponId(couponId);
        targetUsage.setUsageCount(2);

        MemberCouponUsage otherUsage = new MemberCouponUsage();
        otherUsage.setMemberId(otherMemberId);
        otherUsage.setCouponId(couponId);
        otherUsage.setUsageCount(4);

        int insertedTarget = couponMapper.insertUsage(targetUsage);
        int insertedOther = couponMapper.insertUsage(otherUsage);

        assertEquals(1, insertedTarget);
        assertEquals(1, insertedOther);
        assertEquals(2, couponMapper.countUsage(targetMemberId, couponId));
        assertEquals(4, couponMapper.countUsage(otherMemberId, couponId));

        Map<String, Object> saved = jdbcTemplate.queryForMap(
                "SELECT usage_count, last_used_at, created_at, updated_at "
                        + "FROM member_coupon_usage WHERE member_id = ? AND coupon_id = ?",
                targetMemberId,
                couponId);
        assertEquals(2, ((Number) saved.get("usage_count")).intValue());
        assertNotNull(saved.get("last_used_at"));
        assertNotNull(saved.get("created_at"));
        assertNotNull(saved.get("updated_at"));
    }

    private Long insertCoupon(
            String couponCode,
            String discountType,
            BigDecimal discountValue,
            LocalDateTime validFrom,
            LocalDateTime validTo,
            BigDecimal minPurchaseAmount,
            int usageLimit,
            boolean isActive) {
        String sql = """
                SELECT coupon_id
                FROM FINAL TABLE (
                    INSERT INTO coupons (
                        coupon_code,
                        discount_type,
                        discount_value,
                        valid_from,
                        valid_to,
                        min_purchase_amount,
                        usage_limit,
                        is_active
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                )
                """;

        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, couponCode),
                new SqlParameterValue(Types.VARCHAR, discountType),
                new SqlParameterValue(Types.DECIMAL, discountValue),
                new SqlParameterValue(Types.TIMESTAMP, Timestamp.valueOf(validFrom)),
                new SqlParameterValue(Types.TIMESTAMP, Timestamp.valueOf(validTo)),
                new SqlParameterValue(Types.DECIMAL, minPurchaseAmount),
                new SqlParameterValue(Types.INTEGER, usageLimit),
                new SqlParameterValue(Types.BOOLEAN, isActive));
    }

    private static String uniqueCouponCode(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }
}