-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT COLOR_ID, COLOR_NAME, COLOR_CODE, SWATCH_TYPE, SORT_ORDER, IS_ACTIVE, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.COLORS ORDER BY COLOR_ID;
