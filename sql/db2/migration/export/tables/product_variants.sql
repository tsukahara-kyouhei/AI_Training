-- Read-only SELECT for product_variants.
BEGIN TRANSACTION READ ONLY;
SELECT "product_variant_id", "product_id", "product_code", "color_id", "unit_price", "stock_quantity", "created_at", "updated_at"
FROM public."product_variants"
ORDER BY "product_variant_id";
ROLLBACK;
