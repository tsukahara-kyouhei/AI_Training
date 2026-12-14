-- Read-only SELECT for order_status_histories.
BEGIN TRANSACTION READ ONLY;
SELECT "order_status_history_id", "order_id", "status", "changed_by_system", "changed_at"
FROM public."order_status_histories"
ORDER BY "order_status_history_id";
ROLLBACK;
