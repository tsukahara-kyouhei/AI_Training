-- Read-only SELECT for member_favorites.
BEGIN TRANSACTION READ ONLY;
SELECT "member_id", "product_id", "created_at", "updated_at"
FROM public."member_favorites"
ORDER BY "member_id", "product_id";
ROLLBACK;
