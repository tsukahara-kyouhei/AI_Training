-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT PRODUCT_ID, USAGE_ID, TASTE_ID, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.PRODUCT_STORAGE_ATTRIBUTES ORDER BY PRODUCT_ID;
