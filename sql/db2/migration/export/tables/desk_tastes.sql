-- Read-only SELECT for desk_tastes.
BEGIN TRANSACTION READ ONLY;
SELECT "taste_id", "display_name", "sort_order", "is_active", "created_at", "updated_at"
FROM public."desk_tastes"
ORDER BY "taste_id";
ROLLBACK;
