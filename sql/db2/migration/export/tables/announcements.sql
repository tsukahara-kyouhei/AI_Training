-- Read-only SELECT for announcements.
BEGIN TRANSACTION READ ONLY;
SELECT "announcement_id", "title", "summary", "body", "published_start_at", "published_end_at", "is_active", "created_at", "updated_at"
FROM public."announcements"
ORDER BY "announcement_id";
ROLLBACK;
