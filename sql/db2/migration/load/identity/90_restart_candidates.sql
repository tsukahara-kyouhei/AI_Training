-- CANDIDATE ONLY: Db2 LUW 12.1.5.0 execution syntax is not verified by this asset.
-- Run only after approved data load, while app and Batch writers are stopped.
-- Replace <TARGET_SCHEMA> and every <RESTART_VALUE> from the loaded target data.
-- Non-empty tables: candidate MAX(id)+1. Empty tables: approved identity/sequence START value.
-- Never query NEXT VALUE FOR merely to inspect a production sequence; it advances state.
-- Production maxima and source sequence current state are not inferred from development data.

-- announcements.announcement_id; source=public.announcements_announcement_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.ANNOUNCEMENTS ALTER COLUMN ANNOUNCEMENT_ID RESTART WITH <RESTART_VALUE>;

-- chair_functions.function_id; source=public.chair_functions_function_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.CHAIR_FUNCTIONS ALTER COLUMN FUNCTION_ID RESTART WITH <RESTART_VALUE>;

-- chair_materials.material_id; source=public.chair_materials_material_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.CHAIR_MATERIALS ALTER COLUMN MATERIAL_ID RESTART WITH <RESTART_VALUE>;

-- chair_tastes.taste_id; source=public.chair_tastes_taste_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.CHAIR_TASTES ALTER COLUMN TASTE_ID RESTART WITH <RESTART_VALUE>;

-- colors.color_id; source=public.colors_color_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.COLORS ALTER COLUMN COLOR_ID RESTART WITH <RESTART_VALUE>;

-- coupons.coupon_id; source=public.coupons_coupon_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.COUPONS ALTER COLUMN COUPON_ID RESTART WITH <RESTART_VALUE>;

-- desk_tastes.taste_id; source=public.desk_tastes_taste_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.DESK_TASTES ALTER COLUMN TASTE_ID RESTART WITH <RESTART_VALUE>;

-- desk_top_shapes.top_shape_id; source=public.desk_top_shapes_top_shape_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.DESK_TOP_SHAPES ALTER COLUMN TOP_SHAPE_ID RESTART WITH <RESTART_VALUE>;

-- inquiries.inquiry_id; source=public.inquiries_inquiry_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.INQUIRIES ALTER COLUMN INQUIRY_ID RESTART WITH <RESTART_VALUE>;

-- member_additional_addresses.member_address_id; source=public.member_additional_addresses_member_address_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.MEMBER_ADDITIONAL_ADDRESSES ALTER COLUMN MEMBER_ADDRESS_ID RESTART WITH <RESTART_VALUE>;

-- member_coupon_usage.usage_id; source=public.member_coupon_usage_usage_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.MEMBER_COUPON_USAGE ALTER COLUMN USAGE_ID RESTART WITH <RESTART_VALUE>;

-- members.member_id; source=public.members_member_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.MEMBERS ALTER COLUMN MEMBER_ID RESTART WITH <RESTART_VALUE>;

-- order_items.order_item_id; source=public.order_items_order_item_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.ORDER_ITEMS ALTER COLUMN ORDER_ITEM_ID RESTART WITH <RESTART_VALUE>;

-- order_status_histories.order_status_history_id; source=public.order_status_histories_order_status_history_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.ORDER_STATUS_HISTORIES ALTER COLUMN ORDER_STATUS_HISTORY_ID RESTART WITH <RESTART_VALUE>;

-- orders.order_id; source=public.orders_order_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.ORDERS ALTER COLUMN ORDER_ID RESTART WITH <RESTART_VALUE>;

-- product_review.review_id; source=public.product_review_review_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.PRODUCT_REVIEW ALTER COLUMN REVIEW_ID RESTART WITH <RESTART_VALUE>;

-- product_variants.product_variant_id; source=public.product_variants_product_variant_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.PRODUCT_VARIANTS ALTER COLUMN PRODUCT_VARIANT_ID RESTART WITH <RESTART_VALUE>;

-- products.product_id; source=public.products_product_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.PRODUCTS ALTER COLUMN PRODUCT_ID RESTART WITH <RESTART_VALUE>;

-- storage_tastes.taste_id; source=public.storage_tastes_taste_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.STORAGE_TASTES ALTER COLUMN TASTE_ID RESTART WITH <RESTART_VALUE>;

-- storage_usages.usage_id; source=public.storage_usages_usage_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.STORAGE_USAGES ALTER COLUMN USAGE_ID RESTART WITH <RESTART_VALUE>;

-- tax_rates.tax_rate_id; source=public.tax_rates_tax_rate_id_seq; value is data-dependent.
ALTER TABLE <TARGET_SCHEMA>.TAX_RATES ALTER COLUMN TAX_RATE_ID RESTART WITH <RESTART_VALUE>;

-- Source batch_job_seq -> candidate BATCH_JOB_INSTANCE_SEQ; verify official Spring Batch mapping.
ALTER SEQUENCE <TARGET_SCHEMA>.BATCH_JOB_INSTANCE_SEQ RESTART WITH <RESTART_VALUE>;

-- Source batch_job_execution_seq -> candidate BATCH_JOB_EXECUTION_SEQ; verify official Spring Batch mapping.
ALTER SEQUENCE <TARGET_SCHEMA>.BATCH_JOB_EXECUTION_SEQ RESTART WITH <RESTART_VALUE>;

-- Source batch_step_execution_seq -> candidate BATCH_STEP_EXECUTION_SEQ; verify official Spring Batch mapping.
ALTER SEQUENCE <TARGET_SCHEMA>.BATCH_STEP_EXECUTION_SEQ RESTART WITH <RESTART_VALUE>;
