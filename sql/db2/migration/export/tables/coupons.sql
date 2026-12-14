-- Read-only SELECT for coupons.
BEGIN TRANSACTION READ ONLY;
SELECT "coupon_id", "coupon_code", "discount_type", "discount_value", "valid_from", "valid_to", "min_purchase_amount", "usage_limit", "is_active", "created_at", "updated_at"
FROM public."coupons"
ORDER BY "coupon_id";
ROLLBACK;
