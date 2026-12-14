-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.BATCH_STEP_EXECUTION (
    STEP_EXECUTION_ID,
    VERSION,
    STEP_NAME,
    JOB_EXECUTION_ID,
    CREATE_TIME,
    START_TIME,
    END_TIME,
    STATUS,
    COMMIT_COUNT,
    READ_COUNT,
    FILTER_COUNT,
    WRITE_COUNT,
    READ_SKIP_COUNT,
    WRITE_SKIP_COUNT,
    PROCESS_SKIP_COUNT,
    ROLLBACK_COUNT,
    EXIT_CODE,
    EXIT_MESSAGE,
    LAST_UPDATED
) VALUES (
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?
);
