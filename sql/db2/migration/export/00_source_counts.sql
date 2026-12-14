-- PostgreSQL 18.6 read-only row counts; development snapshot only.
BEGIN TRANSACTION READ ONLY;
SELECT 'announcements' AS table_name, COUNT(*)::bigint AS row_count FROM public."announcements"
UNION ALL
SELECT 'batch_job_execution' AS table_name, COUNT(*)::bigint AS row_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution_context' AS table_name, COUNT(*)::bigint AS row_count FROM public."batch_job_execution_context"
UNION ALL
SELECT 'batch_job_execution_params' AS table_name, COUNT(*)::bigint AS row_count FROM public."batch_job_execution_params"
UNION ALL
SELECT 'batch_job_instance' AS table_name, COUNT(*)::bigint AS row_count FROM public."batch_job_instance"
UNION ALL
SELECT 'batch_step_execution' AS table_name, COUNT(*)::bigint AS row_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution_context' AS table_name, COUNT(*)::bigint AS row_count FROM public."batch_step_execution_context"
UNION ALL
SELECT 'chair_functions' AS table_name, COUNT(*)::bigint AS row_count FROM public."chair_functions"
UNION ALL
SELECT 'chair_materials' AS table_name, COUNT(*)::bigint AS row_count FROM public."chair_materials"
UNION ALL
SELECT 'chair_tastes' AS table_name, COUNT(*)::bigint AS row_count FROM public."chair_tastes"
UNION ALL
SELECT 'colors' AS table_name, COUNT(*)::bigint AS row_count FROM public."colors"
UNION ALL
SELECT 'coupons' AS table_name, COUNT(*)::bigint AS row_count FROM public."coupons"
UNION ALL
SELECT 'desk_tastes' AS table_name, COUNT(*)::bigint AS row_count FROM public."desk_tastes"
UNION ALL
SELECT 'desk_top_shapes' AS table_name, COUNT(*)::bigint AS row_count FROM public."desk_top_shapes"
UNION ALL
SELECT 'inquiries' AS table_name, COUNT(*)::bigint AS row_count FROM public."inquiries"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, COUNT(*)::bigint AS row_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_coupon_usage' AS table_name, COUNT(*)::bigint AS row_count FROM public."member_coupon_usage"
UNION ALL
SELECT 'member_favorites' AS table_name, COUNT(*)::bigint AS row_count FROM public."member_favorites"
UNION ALL
SELECT 'members' AS table_name, COUNT(*)::bigint AS row_count FROM public."members"
UNION ALL
SELECT 'order_items' AS table_name, COUNT(*)::bigint AS row_count FROM public."order_items"
UNION ALL
SELECT 'order_number_counters' AS table_name, COUNT(*)::bigint AS row_count FROM public."order_number_counters"
UNION ALL
SELECT 'order_status_histories' AS table_name, COUNT(*)::bigint AS row_count FROM public."order_status_histories"
UNION ALL
SELECT 'orders' AS table_name, COUNT(*)::bigint AS row_count FROM public."orders"
UNION ALL
SELECT 'popular_product_rankings' AS table_name, COUNT(*)::bigint AS row_count FROM public."popular_product_rankings"
UNION ALL
SELECT 'product_chair_attributes' AS table_name, COUNT(*)::bigint AS row_count FROM public."product_chair_attributes"
UNION ALL
SELECT 'product_desk_attributes' AS table_name, COUNT(*)::bigint AS row_count FROM public."product_desk_attributes"
UNION ALL
SELECT 'product_review' AS table_name, COUNT(*)::bigint AS row_count FROM public."product_review"
UNION ALL
SELECT 'product_storage_attributes' AS table_name, COUNT(*)::bigint AS row_count FROM public."product_storage_attributes"
UNION ALL
SELECT 'product_variants' AS table_name, COUNT(*)::bigint AS row_count FROM public."product_variants"
UNION ALL
SELECT 'products' AS table_name, COUNT(*)::bigint AS row_count FROM public."products"
UNION ALL
SELECT 'recommended_related_products' AS table_name, COUNT(*)::bigint AS row_count FROM public."recommended_related_products"
UNION ALL
SELECT 'storage_tastes' AS table_name, COUNT(*)::bigint AS row_count FROM public."storage_tastes"
UNION ALL
SELECT 'storage_usages' AS table_name, COUNT(*)::bigint AS row_count FROM public."storage_usages"
UNION ALL
SELECT 'tax_rates' AS table_name, COUNT(*)::bigint AS row_count FROM public."tax_rates"
ORDER BY table_name;
ROLLBACK;
