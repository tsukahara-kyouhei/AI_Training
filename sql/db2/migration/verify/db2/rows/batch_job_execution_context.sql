-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT JOB_EXECUTION_ID, SHORT_CONTEXT, SERIALIZED_CONTEXT FROM <TARGET_SCHEMA>.BATCH_JOB_EXECUTION_CONTEXT ORDER BY JOB_EXECUTION_ID;
