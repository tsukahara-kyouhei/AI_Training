-- Read-only SELECT for batch_step_execution_context.
BEGIN TRANSACTION READ ONLY;
SELECT "step_execution_id", "short_context", "serialized_context"
FROM public."batch_step_execution_context"
ORDER BY "step_execution_id";
ROLLBACK;
