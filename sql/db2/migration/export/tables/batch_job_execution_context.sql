-- Read-only SELECT for batch_job_execution_context.
BEGIN TRANSACTION READ ONLY;
SELECT "job_execution_id", "short_context", "serialized_context"
FROM public."batch_job_execution_context"
ORDER BY "job_execution_id";
ROLLBACK;
