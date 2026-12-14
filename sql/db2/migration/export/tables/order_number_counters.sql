-- Read-only SELECT for order_number_counters.
BEGIN TRANSACTION READ ONLY;
SELECT "order_date", "last_sequence", "created_at", "updated_at"
FROM public."order_number_counters"
ORDER BY "order_date";
ROLLBACK;
