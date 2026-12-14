-- Read-only SELECT for product_review.
BEGIN TRANSACTION READ ONLY;
SELECT "review_id", "member_id", "product_id", "rating", "title", "body", "published", "created_at", "updated_at"
FROM public."product_review"
ORDER BY "review_id";
ROLLBACK;
