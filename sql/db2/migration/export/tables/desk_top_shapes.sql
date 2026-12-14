-- Read-only SELECT for desk_top_shapes.
BEGIN TRANSACTION READ ONLY;
SELECT "top_shape_id", "display_name", "sort_order", "is_active", "created_at", "updated_at"
FROM public."desk_top_shapes"
ORDER BY "top_shape_id";
ROLLBACK;
