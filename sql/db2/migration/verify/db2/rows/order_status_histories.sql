-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT ORDER_STATUS_HISTORY_ID, ORDER_ID, STATUS, CHANGED_BY_SYSTEM, CHANGED_AT FROM <TARGET_SCHEMA>.ORDER_STATUS_HISTORIES ORDER BY ORDER_STATUS_HISTORY_ID;
