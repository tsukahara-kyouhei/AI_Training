-- PostgreSQL 18.6 read-only duplicate groups for defined primary keys.
BEGIN TRANSACTION READ ONLY;
SELECT 'announcements' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "announcement_id", COUNT(*) FROM public."announcements" GROUP BY "announcement_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'batch_job_execution' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "job_execution_id", COUNT(*) FROM public."batch_job_execution" GROUP BY "job_execution_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'batch_job_execution_context' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "job_execution_id", COUNT(*) FROM public."batch_job_execution_context" GROUP BY "job_execution_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'batch_job_instance' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "job_instance_id", COUNT(*) FROM public."batch_job_instance" GROUP BY "job_instance_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'batch_step_execution' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "step_execution_id", COUNT(*) FROM public."batch_step_execution" GROUP BY "step_execution_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'batch_step_execution_context' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "step_execution_id", COUNT(*) FROM public."batch_step_execution_context" GROUP BY "step_execution_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'chair_functions' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "function_id", COUNT(*) FROM public."chair_functions" GROUP BY "function_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'chair_materials' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "material_id", COUNT(*) FROM public."chair_materials" GROUP BY "material_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'chair_tastes' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "taste_id", COUNT(*) FROM public."chair_tastes" GROUP BY "taste_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'colors' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "color_id", COUNT(*) FROM public."colors" GROUP BY "color_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'coupons' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "coupon_id", COUNT(*) FROM public."coupons" GROUP BY "coupon_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'desk_tastes' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "taste_id", COUNT(*) FROM public."desk_tastes" GROUP BY "taste_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'desk_top_shapes' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "top_shape_id", COUNT(*) FROM public."desk_top_shapes" GROUP BY "top_shape_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'inquiries' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "inquiry_id", COUNT(*) FROM public."inquiries" GROUP BY "inquiry_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'member_additional_addresses' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "member_address_id", COUNT(*) FROM public."member_additional_addresses" GROUP BY "member_address_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'member_coupon_usage' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "usage_id", COUNT(*) FROM public."member_coupon_usage" GROUP BY "usage_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'member_favorites' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "member_id", "product_id", COUNT(*) FROM public."member_favorites" GROUP BY "member_id", "product_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'members' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "member_id", COUNT(*) FROM public."members" GROUP BY "member_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'order_items' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "order_item_id", COUNT(*) FROM public."order_items" GROUP BY "order_item_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'order_number_counters' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "order_date", COUNT(*) FROM public."order_number_counters" GROUP BY "order_date" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'order_status_histories' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "order_status_history_id", COUNT(*) FROM public."order_status_histories" GROUP BY "order_status_history_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'orders' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "order_id", COUNT(*) FROM public."orders" GROUP BY "order_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'popular_product_rankings' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "ranking_date", "rank", COUNT(*) FROM public."popular_product_rankings" GROUP BY "ranking_date", "rank" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'product_chair_attributes' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "product_id", COUNT(*) FROM public."product_chair_attributes" GROUP BY "product_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'product_desk_attributes' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "product_id", COUNT(*) FROM public."product_desk_attributes" GROUP BY "product_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'product_review' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "review_id", COUNT(*) FROM public."product_review" GROUP BY "review_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'product_storage_attributes' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "product_id", COUNT(*) FROM public."product_storage_attributes" GROUP BY "product_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'product_variants' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "product_variant_id", COUNT(*) FROM public."product_variants" GROUP BY "product_variant_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'products' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "product_id", COUNT(*) FROM public."products" GROUP BY "product_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'recommended_related_products' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "recommendation_date", "source_product_id", "rank", COUNT(*) FROM public."recommended_related_products" GROUP BY "recommendation_date", "source_product_id", "rank" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'storage_tastes' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "taste_id", COUNT(*) FROM public."storage_tastes" GROUP BY "taste_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'storage_usages' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "usage_id", COUNT(*) FROM public."storage_usages" GROUP BY "usage_id" HAVING COUNT(*) > 1) d
UNION ALL
SELECT 'tax_rates' AS table_name, COUNT(*)::bigint AS duplicate_key_groups FROM (SELECT "tax_rate_id", COUNT(*) FROM public."tax_rates" GROUP BY "tax_rate_id" HAVING COUNT(*) > 1) d
ORDER BY table_name;
ROLLBACK;
