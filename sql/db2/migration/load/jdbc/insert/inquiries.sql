-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.INQUIRIES (
    INQUIRY_ID,
    MEMBER_ID,
    COMPANY_NAME,
    DEPARTMENT_NAME,
    LAST_NAME,
    FIRST_NAME,
    EMAIL,
    PHONE,
    INQUIRY_TYPE,
    ORDER_PHASE,
    PRODUCT_NAME,
    PRODUCT_CODE,
    MESSAGE,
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
    ?,
    ?
);
