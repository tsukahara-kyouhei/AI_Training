package jp.co.skig.officeorder.integration.postgres;

import jp.co.skig.officeorder.mapper.CouponMapper;
import jp.co.skig.officeorder.model.coupon.Coupon;
import jp.co.skig.officeorder.model.coupon.MemberCouponUsage;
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
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class CouponMapperIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CouponMapper couponMapper;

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
    void findByCodeReturnsInsertedCouponAndMissingCodeReturnsNull() {
        long couponId = insertCoupon("PG-FIND-001", "FIXED", 500.0);

        Coupon found = couponMapper.findByCode("PG-FIND-001");
        Coupon missing = couponMapper.findByCode("PG-NOT-FOUND");

        assertNotNull(found);
        assertEquals(couponId, found.getCouponId());
        assertEquals("PG-FIND-001", found.getCouponCode());
        assertEquals(Coupon.DiscountType.FIXED, found.getDiscountType());
        assertEquals(500.0, found.getDiscountValue());
        assertNull(missing);
    }

    @Test
    @Transactional
    void countUsageAndInsertUsageUseSchemaRows() {
        long couponId = insertCoupon("PG-USAGE-001", "PERCENT", 10.0);
        MemberCouponUsage usage = new MemberCouponUsage();
        usage.setMemberId(987654321L);
        usage.setCouponId(couponId);
        usage.setUsageCount(3);

        assertEquals(0, couponMapper.countUsage(987654321L, couponId));
        assertEquals(1, couponMapper.insertUsage(usage));
        assertEquals(3, couponMapper.countUsage(987654321L, couponId));

        jdbcTemplate.update("UPDATE member_coupon_usage SET usage_count = 5 WHERE member_id = ? AND coupon_id = ?",
                987654321L, couponId);
        sqlSessionTemplate.clearCache();
        assertEquals(5, couponMapper.countUsage(987654321L, couponId));
    }

    private long insertCoupon(String code, String discountType, double discountValue) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO coupons (
                    coupon_code, discount_type, discount_value, valid_from, valid_to,
                    min_purchase_amount, usage_limit, is_active
                ) VALUES (?, ?, ?, TIMESTAMP '2020-01-01 00:00:00',
                          TIMESTAMP '2030-01-01 00:00:00', 1000.00, 5, TRUE)
                RETURNING coupon_id
                """, Long.class, code, discountType, discountValue);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
