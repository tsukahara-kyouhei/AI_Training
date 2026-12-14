-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT REVIEW_ID, MEMBER_ID, PRODUCT_ID, RATING, TITLE, BODY, PUBLISHED, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.PRODUCT_REVIEW ORDER BY REVIEW_ID;
