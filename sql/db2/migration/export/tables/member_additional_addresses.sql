-- Read-only SELECT for member_additional_addresses.
BEGIN TRANSACTION READ ONLY;
SELECT "member_address_id", "member_id", "last_name", "first_name", "last_name_kana", "first_name_kana", "company_name", "department_name", "postal_code", "prefecture", "city", "address_line", "delivery_floor", "has_elevator", "daytime_phone", "fax", "created_at", "updated_at"
FROM public."member_additional_addresses"
ORDER BY "member_address_id";
ROLLBACK;
