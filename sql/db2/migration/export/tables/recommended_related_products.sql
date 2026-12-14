-- Read-only SELECT for recommended_related_products.
BEGIN TRANSACTION READ ONLY;
SELECT "recommendation_date", "source_product_id", "rank", "recommended_product_id", "score", "created_at", "updated_at"
FROM public."recommended_related_products"
ORDER BY "recommendation_date", "source_product_id", "rank";
ROLLBACK;
