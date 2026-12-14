-- Read-only SELECT for product_storage_attributes.
BEGIN TRANSACTION READ ONLY;
SELECT "product_id", "usage_id", "taste_id", "created_at", "updated_at"
FROM public."product_storage_attributes"
ORDER BY "product_id";
ROLLBACK;
