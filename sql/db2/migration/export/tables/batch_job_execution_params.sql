-- Read-only SELECT for batch_job_execution_params.
BEGIN TRANSACTION READ ONLY;
SELECT "job_execution_id", "parameter_name", "parameter_type", "parameter_value", "identifying"
FROM public."batch_job_execution_params"
ORDER BY "job_execution_id", "parameter_name", "parameter_type", "parameter_value", "identifying";
ROLLBACK;
