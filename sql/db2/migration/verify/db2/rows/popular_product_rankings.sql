-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT RANKING_DATE, RANK, PRODUCT_ID, SOLD_QUANTITY_1M, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.POPULAR_PRODUCT_RANKINGS ORDER BY RANKING_DATE, RANK;
