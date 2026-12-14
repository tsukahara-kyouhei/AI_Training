-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT COUPON_ID, COUPON_CODE, DISCOUNT_TYPE, DISCOUNT_VALUE, VALID_FROM, VALID_TO, MIN_PURCHASE_AMOUNT, USAGE_LIMIT, IS_ACTIVE, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.COUPONS ORDER BY COUPON_ID;
