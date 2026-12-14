-- Read-only SELECT for chair_materials.
BEGIN TRANSACTION READ ONLY;
SELECT "material_id", "display_name", "sort_order", "is_active", "created_at", "updated_at"
FROM public."chair_materials"
ORDER BY "material_id";
ROLLBACK;
