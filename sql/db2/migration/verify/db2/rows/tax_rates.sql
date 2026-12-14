-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT TAX_RATE_ID, TAX_RATE_PERCENT, EFFECTIVE_START_AT, EFFECTIVE_END_AT, IS_ACTIVE, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.TAX_RATES ORDER BY TAX_RATE_ID;
