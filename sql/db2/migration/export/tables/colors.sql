-- Read-only SELECT for colors.
BEGIN TRANSACTION READ ONLY;
SELECT "color_id", "color_name", "color_code", "swatch_type", "sort_order", "is_active", "created_at", "updated_at"
FROM public."colors"
ORDER BY "color_id";
ROLLBACK;
