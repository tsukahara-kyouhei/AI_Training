-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template. No primary key exists; do not assume stable row order. Compare as a multiset including duplicate multiplicity or use an approved staging ordinal.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT JOB_EXECUTION_ID, PARAMETER_NAME, PARAMETER_TYPE, PARAMETER_VALUE, IDENTIFYING FROM <TARGET_SCHEMA>.BATCH_JOB_EXECUTION_PARAMS;
