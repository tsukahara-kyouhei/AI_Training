-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.ANNOUNCEMENTS (
    ANNOUNCEMENT_ID,
    TITLE,
    SUMMARY,
    BODY,
    PUBLISHED_START_AT,
    PUBLISHED_END_AT,
    IS_ACTIVE,
    CREATED_AT,
    UPDATED_AT
) VALUES (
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
