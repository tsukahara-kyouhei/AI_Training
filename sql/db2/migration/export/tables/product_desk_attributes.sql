-- Read-only SELECT for product_desk_attributes.
BEGIN TRANSACTION READ ONLY;
SELECT "product_id", "top_shape_id", "width_mm", "depth_mm", "height_mm", "taste_id", "created_at", "updated_at"
FROM public."product_desk_attributes"
ORDER BY "product_id";
ROLLBACK;
