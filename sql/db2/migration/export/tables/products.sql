-- Read-only SELECT for products.
BEGIN TRANSACTION READ ONLY;
SELECT "product_id", "product_name", "category_id", "description", "assembly_available", "assembly_fee", "has_variation", "variation_group_id", "variation_name", "sale_start_at", "sale_end_at", "created_at", "updated_at"
FROM public."products"
ORDER BY "product_id";
ROLLBACK;
