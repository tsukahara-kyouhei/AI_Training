-- Read-only SELECT for product_chair_attributes.
BEGIN TRANSACTION READ ONLY;
SELECT "product_id", "function_id", "material_id", "taste_id", "created_at", "updated_at"
FROM public."product_chair_attributes"
ORDER BY "product_id";
ROLLBACK;
