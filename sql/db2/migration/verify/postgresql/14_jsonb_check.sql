-- PostgreSQL read-only JSONB summary; development orders table currently has zero rows.
BEGIN TRANSACTION READ ONLY;
SELECT COUNT(*) AS rows_total, COUNT(*) FILTER (WHERE payment_instruction IS NULL) AS null_rows, COUNT(*) FILTER (WHERE payment_instruction IS NOT NULL) AS non_null_rows, COUNT(*) FILTER (WHERE payment_instruction IS NOT NULL AND jsonb_typeof(payment_instruction) <> 'object') AS non_object_rows FROM public.orders;
ROLLBACK;
