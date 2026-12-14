-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT MEMBER_ID, PRODUCT_ID, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.MEMBER_FAVORITES ORDER BY MEMBER_ID, PRODUCT_ID;
