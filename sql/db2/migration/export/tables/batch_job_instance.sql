-- Read-only SELECT for batch_job_instance.
BEGIN TRANSACTION READ ONLY;
SELECT "job_instance_id", "version", "job_name", "job_key"
FROM public."batch_job_instance"
ORDER BY "job_instance_id";
ROLLBACK;
