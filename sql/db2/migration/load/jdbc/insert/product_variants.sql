-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.PRODUCT_VARIANTS (
    PRODUCT_VARIANT_ID,
    PRODUCT_ID,
    PRODUCT_CODE,
    COLOR_ID,
    UNIT_PRICE,
    STOCK_QUANTITY,
    CREATED_AT,
    UPDATED_AT
) VALUES (
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?
);
