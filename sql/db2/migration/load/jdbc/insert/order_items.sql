-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.ORDER_ITEMS (
    ORDER_ITEM_ID,
    ORDER_ID,
    PRODUCT_CODE,
    PRODUCT_NAME,
    COLOR_NAME,
    UNIT_PRICE,
    QUANTITY,
    LINE_SUBTOTAL,
    LINE_TAX_AMOUNT,
    LINE_TOTAL_AMOUNT,
    ASSEMBLY_AVAILABLE,
    ASSEMBLY_FEE,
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
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?
);
