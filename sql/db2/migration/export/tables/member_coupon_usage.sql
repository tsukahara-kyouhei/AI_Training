-- Read-only SELECT for member_coupon_usage.
BEGIN TRANSACTION READ ONLY;
SELECT "usage_id", "member_id", "coupon_id", "usage_count", "last_used_at", "created_at", "updated_at"
FROM public."member_coupon_usage"
ORDER BY "usage_id";
ROLLBACK;
