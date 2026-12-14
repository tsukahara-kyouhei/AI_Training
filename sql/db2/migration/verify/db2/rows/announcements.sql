-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT ANNOUNCEMENT_ID, TITLE, SUMMARY, BODY, PUBLISHED_START_AT, PUBLISHED_END_AT, IS_ACTIVE, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.ANNOUNCEMENTS ORDER BY ANNOUNCEMENT_ID;
