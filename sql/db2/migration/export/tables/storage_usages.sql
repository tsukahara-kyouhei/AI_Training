-- Read-only SELECT for storage_usages.
BEGIN TRANSACTION READ ONLY;
SELECT "usage_id", "display_name", "sort_order", "is_active", "created_at", "updated_at"
FROM public."storage_usages"
ORDER BY "usage_id";
ROLLBACK;
