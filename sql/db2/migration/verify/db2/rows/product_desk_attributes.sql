-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT PRODUCT_ID, TOP_SHAPE_ID, WIDTH_MM, DEPTH_MM, HEIGHT_MM, TASTE_ID, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.PRODUCT_DESK_ATTRIBUTES ORDER BY PRODUCT_ID;
