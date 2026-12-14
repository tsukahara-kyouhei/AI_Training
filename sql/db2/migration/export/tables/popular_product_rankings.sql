-- Read-only SELECT for popular_product_rankings.
BEGIN TRANSACTION READ ONLY;
SELECT "ranking_date", "rank", "product_id", "sold_quantity_1m", "created_at", "updated_at"
FROM public."popular_product_rankings"
ORDER BY "ranking_date", "rank";
ROLLBACK;
