-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT JOB_INSTANCE_ID, VERSION, JOB_NAME, JOB_KEY FROM <TARGET_SCHEMA>.BATCH_JOB_INSTANCE ORDER BY JOB_INSTANCE_ID;
