-- Compare typed values with the corresponding PostgreSQL export query; this is a read-only template.
-- Replace <TARGET_SCHEMA> only after schema approval.
SELECT TOP_SHAPE_ID, DISPLAY_NAME, SORT_ORDER, IS_ACTIVE, CREATED_AT, UPDATED_AT FROM <TARGET_SCHEMA>.DESK_TOP_SHAPES ORDER BY TOP_SHAPE_ID;
