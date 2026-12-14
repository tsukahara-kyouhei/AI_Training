-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT USAGE_ID, MEMBER_ID, COUPON_ID, USAGE_COUNT, LAST_USED_AT, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.MEMBER_COUPON_USAGE ORDER BY USAGE_ID;
