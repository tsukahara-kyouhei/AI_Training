-- Read-only SELECT for orders.
BEGIN TRANSACTION READ ONLY;
SELECT "order_id", "order_number", "order_datetime", "order_status", "customer_type", "personal_or_corporate", "member_id", "customer_last_name", "customer_first_name", "customer_last_name_kana", "customer_first_name_kana", "company_name", "department_name", "customer_email", "daytime_phone", "shipping_fax", "shipping_postal_code", "shipping_prefecture", "shipping_city", "shipping_address_line", "shipping_floor", "shipping_has_elevator", "payment_method", ("payment_instruction"::text) AS "payment_instruction", "shipping_method", "shipping_fee", "assembly_fee_total", "subtotal_amount", "tax_amount", "total_amount", "receipt_issued", "note", "created_at", "updated_at", "applied_coupon_code", "coupon_discount_amount"
FROM public."orders"
ORDER BY "order_id";
ROLLBACK;
