-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT PRODUCT_VARIANT_ID, PRODUCT_ID, PRODUCT_CODE, COLOR_ID, UNIT_PRICE, STOCK_QUANTITY, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.PRODUCT_VARIANTS ORDER BY PRODUCT_VARIANT_ID;
