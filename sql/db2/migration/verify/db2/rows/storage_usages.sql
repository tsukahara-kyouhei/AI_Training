-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT USAGE_ID, DISPLAY_NAME, SORT_ORDER, IS_ACTIVE, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.STORAGE_USAGES ORDER BY USAGE_ID;
