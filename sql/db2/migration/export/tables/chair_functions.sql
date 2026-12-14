-- Read-only SELECT for chair_functions.
BEGIN TRANSACTION READ ONLY;
SELECT "function_id", "display_name", "sort_order", "is_active", "created_at", "updated_at"
FROM public."chair_functions"
ORDER BY "function_id";
ROLLBACK;
