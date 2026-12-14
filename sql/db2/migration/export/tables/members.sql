-- Read-only SELECT for members.
BEGIN TRANSACTION READ ONLY;
SELECT "member_id", "personal_or_corporate", "last_name", "first_name", "last_name_kana", "first_name_kana", "company_name", "department_name", "email", "gender", "anniversary_date", "password_hash", "newsletter_opt_in", "postal_code", "prefecture", "city", "address_line", "delivery_floor", "has_elevator", "daytime_phone", "fax", "member_status", "withdrawn_at", "created_at", "updated_at"
FROM public."members"
ORDER BY "member_id";
ROLLBACK;
