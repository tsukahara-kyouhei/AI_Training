-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT STEP_EXECUTION_ID, SHORT_CONTEXT, SERIALIZED_CONTEXT FROM <TARGET_SCHEMA>.BATCH_STEP_EXECUTION_CONTEXT ORDER BY STEP_EXECUTION_ID;
