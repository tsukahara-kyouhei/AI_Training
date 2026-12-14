-- Read-only SELECT for batch_job_execution.
BEGIN TRANSACTION READ ONLY;
SELECT "job_execution_id", "version", "job_instance_id", "create_time", "start_time", "end_time", "status", "exit_code", "exit_message", "last_updated"
FROM public."batch_job_execution"
ORDER BY "job_execution_id";
ROLLBACK;
