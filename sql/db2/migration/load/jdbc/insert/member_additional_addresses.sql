-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.MEMBER_ADDITIONAL_ADDRESSES (
    MEMBER_ADDRESS_ID,
    MEMBER_ID,
    LAST_NAME,
    FIRST_NAME,
    LAST_NAME_KANA,
    FIRST_NAME_KANA,
    COMPANY_NAME,
    DEPARTMENT_NAME,
    POSTAL_CODE,
    PREFECTURE,
    CITY,
    ADDRESS_LINE,
    DELIVERY_FLOOR,
    HAS_ELEVATOR,
    DAYTIME_PHONE,
    FAX,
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
    ?,
    ?,
    ?,
    ?
);
