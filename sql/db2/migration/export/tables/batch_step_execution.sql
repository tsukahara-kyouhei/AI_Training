-- Read-only SELECT for batch_step_execution.
BEGIN TRANSACTION READ ONLY;
SELECT "step_execution_id", "version", "step_name", "job_execution_id", "create_time", "start_time", "end_time", "status", "commit_count", "read_count", "filter_count", "write_count", "read_skip_count", "write_skip_count", "process_skip_count", "rollback_count", "exit_code", "exit_message", "last_updated"
FROM public."batch_step_execution"
ORDER BY "step_execution_id";
ROLLBACK;
