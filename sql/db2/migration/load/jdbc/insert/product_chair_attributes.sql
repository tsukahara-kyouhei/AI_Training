-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.PRODUCT_CHAIR_ATTRIBUTES (
    PRODUCT_ID,
    FUNCTION_ID,
    MATERIAL_ID,
    TASTE_ID,
    CREATED_AT,
    UPDATED_AT
) VALUES (
    ?,
    ?,
    ?,
    ?,
    ?,
    ?
);
