-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT ORDER_DATE, LAST_SEQUENCE, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.ORDER_NUMBER_COUNTERS ORDER BY ORDER_DATE;
