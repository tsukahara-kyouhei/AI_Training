-- Read-only SELECT for tax_rates.
BEGIN TRANSACTION READ ONLY;
SELECT "tax_rate_id", "tax_rate_percent", "effective_start_at", "effective_end_at", "is_active", "created_at", "updated_at"
FROM public."tax_rates"
ORDER BY "tax_rate_id";
ROLLBACK;
