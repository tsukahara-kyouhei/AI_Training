-- Read-only SELECT for inquiries.
BEGIN TRANSACTION READ ONLY;
SELECT "inquiry_id", "member_id", "company_name", "department_name", "last_name", "first_name", "email", "phone", "inquiry_type", "order_phase", "product_name", "product_code", "message", "created_at", "updated_at"
FROM public."inquiries"
ORDER BY "inquiry_id";
ROLLBACK;
