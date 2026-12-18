package jp.co.skig.officeorder.migration.transform;

import static jp.co.skig.officeorder.migration.transform.CsvDb2Converter.Column;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Db2移行用CSVの全34テーブル・311列に対する型定義。
 *
 * <p>各リストの順序は {@code migration/load/jdbc/insert/<table>.sql} の列順と一致する。
 * 定義根拠はDb2 DDL、migration/results/01_source_catalog.psv、型マッピング資料および
 * {@code migration/data/<table>.csv} のヘッダーである。CSVレコードの読込みは担当者Aの責務。</p>
 *
 * <p>Db2 DDL上IDENTITYなのは業務21列であり、ここではすべて {@code identityBigint}。
 * Spring BatchのID列はDDL上IDENTITYではなく通常のBIGINT（独立Sequence管理）なので、
 * 元IDを保持する場合も {@code bigint} とする。</p>
 */
public final class CsvDb2TableColumns {

    private static final Map<String, List<Column>> TABLES = build();

    private CsvDb2TableColumns() {
    }

    /** 正規化したテーブル名から列定義を返す。 */
    public static List<Column> forTable(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("テーブル名を指定してください");
        }
        List<Column> columns = TABLES.get(tableName.toLowerCase(Locale.ROOT));
        if (columns == null) {
            throw new IllegalArgumentException("未定義の移行テーブルです: " + tableName);
        }
        return columns;
    }

    /** 34テーブルすべての不変な定義マップを返す。 */
    public static Map<String, List<Column>> all() {
        return TABLES;
    }

    /** 定義済みのテーブル名をアルファベット順で返す。 */
    public static Set<String> tableNames() {
        return Collections.unmodifiableSet(new TreeSet<>(TABLES.keySet()));
    }

    /** 全テーブルの定義列数。 */
    public static int columnCount() {
        return TABLES.values().stream().mapToInt(List::size).sum();
    }

    private static Map<String, List<Column>> build() {
        Map<String, List<Column>> tables = new LinkedHashMap<>();

        add(tables, "announcements",
                Column.identityBigint("announcement_id"),
                Column.varchar("title", 200),
                Column.varchar("summary", 255),
                Column.varchar("body", 4000),
                Column.utcTimestamp("published_start_at"),
                Column.utcTimestamp("published_end_at"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "batch_job_execution",
                Column.bigint("job_execution_id"),
                Column.bigint("version"),
                Column.bigint("job_instance_id"),
                Column.timestamp("create_time"),
                Column.timestamp("start_time"),
                Column.timestamp("end_time"),
                Column.varchar("status", 10),
                Column.varchar("exit_code", 2500),
                Column.varchar("exit_message", 2500),
                Column.timestamp("last_updated"));

        add(tables, "batch_job_execution_context",
                Column.bigint("job_execution_id"),
                Column.varchar("short_context", 2500),
                Column.clob("serialized_context"));

        add(tables, "batch_job_execution_params",
                Column.bigint("job_execution_id"),
                Column.varchar("parameter_name", 100),
                Column.varchar("parameter_type", 100),
                Column.varchar("parameter_value", 2500),
                Column.charText("identifying", 1));

        add(tables, "batch_job_instance",
                Column.bigint("job_instance_id"),
                Column.bigint("version"),
                Column.varchar("job_name", 100),
                Column.varchar("job_key", 32));

        add(tables, "batch_step_execution",
                Column.bigint("step_execution_id"),
                Column.bigint("version"),
                Column.varchar("step_name", 100),
                Column.bigint("job_execution_id"),
                Column.timestamp("create_time"),
                Column.timestamp("start_time"),
                Column.timestamp("end_time"),
                Column.varchar("status", 10),
                Column.bigint("commit_count"),
                Column.bigint("read_count"),
                Column.bigint("filter_count"),
                Column.bigint("write_count"),
                Column.bigint("read_skip_count"),
                Column.bigint("write_skip_count"),
                Column.bigint("process_skip_count"),
                Column.bigint("rollback_count"),
                Column.varchar("exit_code", 2500),
                Column.varchar("exit_message", 2500),
                Column.timestamp("last_updated"));

        add(tables, "batch_step_execution_context",
                Column.bigint("step_execution_id"),
                Column.varchar("short_context", 2500),
                Column.clob("serialized_context"));

        add(tables, "chair_functions",
                Column.identityBigint("function_id"),
                Column.varchar("display_name", 100),
                Column.integer("sort_order"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "chair_materials",
                Column.identityBigint("material_id"),
                Column.varchar("display_name", 100),
                Column.integer("sort_order"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "chair_tastes",
                Column.identityBigint("taste_id"),
                Column.varchar("display_name", 100),
                Column.integer("sort_order"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "colors",
                Column.identityBigint("color_id"),
                Column.varchar("color_name", 40),
                Column.charText("color_code", 7),
                Column.varchar("swatch_type", 32),
                Column.integer("sort_order"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "coupons",
                Column.identityBigint("coupon_id"),
                Column.varchar("coupon_code", 50),
                Column.varchar("discount_type", 10),
                Column.decimal("discount_value", 10, 2),
                Column.timestamp("valid_from"),
                Column.timestamp("valid_to"),
                Column.decimal("min_purchase_amount", 10, 2),
                Column.integer("usage_limit"),
                Column.bool("is_active"),
                Column.timestamp("created_at"),
                Column.timestamp("updated_at"));

        add(tables, "desk_tastes",
                Column.identityBigint("taste_id"),
                Column.varchar("display_name", 100),
                Column.integer("sort_order"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "desk_top_shapes",
                Column.identityBigint("top_shape_id"),
                Column.varchar("display_name", 100),
                Column.integer("sort_order"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "inquiries",
                Column.identityBigint("inquiry_id"),
                Column.bigint("member_id"),
                Column.varchar("company_name", 120),
                Column.varchar("department_name", 120),
                Column.varchar("last_name", 50),
                Column.varchar("first_name", 50),
                Column.varchar("email", 254),
                Column.varchar("phone", 12),
                Column.varchar("inquiry_type", 20),
                Column.varchar("order_phase", 20),
                Column.varchar("product_name", 255),
                Column.varchar("product_code", 32),
                Column.varchar("message", 1000),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "member_additional_addresses",
                Column.identityBigint("member_address_id"),
                Column.bigint("member_id"),
                Column.varchar("last_name", 50),
                Column.varchar("first_name", 50),
                Column.varchar("last_name_kana", 50),
                Column.varchar("first_name_kana", 50),
                Column.varchar("company_name", 120),
                Column.varchar("department_name", 120),
                Column.charText("postal_code", 7),
                Column.varchar("prefecture", 20),
                Column.varchar("city", 120),
                Column.varchar("address_line", 255),
                Column.integer("delivery_floor"),
                Column.bool("has_elevator"),
                Column.varchar("daytime_phone", 12),
                Column.varchar("fax", 12),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "member_coupon_usage",
                Column.identityBigint("usage_id"),
                Column.bigint("member_id"),
                Column.bigint("coupon_id"),
                Column.integer("usage_count"),
                Column.timestamp("last_used_at"),
                Column.timestamp("created_at"),
                Column.timestamp("updated_at"));

        add(tables, "member_favorites",
                Column.bigint("member_id"),
                Column.bigint("product_id"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "members",
                Column.identityBigint("member_id"),
                Column.varchar("personal_or_corporate", 10),
                Column.varchar("last_name", 50),
                Column.varchar("first_name", 50),
                Column.varchar("last_name_kana", 50),
                Column.varchar("first_name_kana", 50),
                Column.varchar("company_name", 120),
                Column.varchar("department_name", 120),
                Column.varchar("email", 254),
                Column.varchar("gender", 10),
                Column.date("anniversary_date"),
                Column.varchar("password_hash", 255),
                Column.bool("newsletter_opt_in"),
                Column.charText("postal_code", 7),
                Column.varchar("prefecture", 20),
                Column.varchar("city", 120),
                Column.varchar("address_line", 255),
                Column.integer("delivery_floor"),
                Column.bool("has_elevator"),
                Column.varchar("daytime_phone", 12),
                Column.varchar("fax", 12),
                Column.varchar("member_status", 10),
                Column.utcTimestamp("withdrawn_at"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "order_items",
                Column.identityBigint("order_item_id"),
                Column.bigint("order_id"),
                Column.varchar("product_code", 32),
                Column.varchar("product_name", 255),
                Column.varchar("color_name", 40),
                Column.decimal("unit_price", 12, 0),
                Column.integer("quantity"),
                Column.decimal("line_subtotal", 12, 0),
                Column.decimal("line_tax_amount", 12, 0),
                Column.decimal("line_total_amount", 12, 0),
                Column.bool("assembly_available"),
                Column.decimal("assembly_fee", 12, 0),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "order_number_counters",
                Column.date("order_date"),
                Column.integer("last_sequence"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "order_status_histories",
                Column.identityBigint("order_status_history_id"),
                Column.bigint("order_id"),
                Column.varchar("status", 20),
                Column.varchar("changed_by_system", 40),
                Column.utcTimestamp("changed_at"));

        add(tables, "orders",
                Column.identityBigint("order_id"),
                Column.varchar("order_number", 20),
                Column.utcTimestamp("order_datetime"),
                Column.varchar("order_status", 20),
                Column.varchar("customer_type", 10),
                Column.varchar("personal_or_corporate", 10),
                Column.bigint("member_id"),
                Column.varchar("customer_last_name", 50),
                Column.varchar("customer_first_name", 50),
                Column.varchar("customer_last_name_kana", 50),
                Column.varchar("customer_first_name_kana", 50),
                Column.varchar("company_name", 120),
                Column.varchar("department_name", 120),
                Column.varchar("customer_email", 254),
                Column.varchar("daytime_phone", 12),
                Column.varchar("shipping_fax", 12),
                Column.charText("shipping_postal_code", 7),
                Column.varchar("shipping_prefecture", 20),
                Column.varchar("shipping_city", 120),
                Column.varchar("shipping_address_line", 255),
                Column.integer("shipping_floor"),
                Column.bool("shipping_has_elevator"),
                Column.varchar("payment_method", 20),
                Column.json("payment_instruction", 4000),
                Column.varchar("shipping_method", 20),
                Column.decimal("shipping_fee", 12, 0),
                Column.decimal("assembly_fee_total", 12, 0),
                Column.decimal("subtotal_amount", 12, 0),
                Column.decimal("tax_amount", 12, 0),
                Column.decimal("total_amount", 12, 0),
                Column.bool("receipt_issued"),
                Column.varchar("note", 500),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"),
                Column.varchar("applied_coupon_code", 50),
                Column.decimal("coupon_discount_amount", 10, 2));

        add(tables, "popular_product_rankings",
                Column.date("ranking_date"),
                Column.smallint("rank"),
                Column.bigint("product_id"),
                Column.integer("sold_quantity_1m"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "product_chair_attributes",
                Column.bigint("product_id"),
                Column.bigint("function_id"),
                Column.bigint("material_id"),
                Column.bigint("taste_id"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "product_desk_attributes",
                Column.bigint("product_id"),
                Column.bigint("top_shape_id"),
                Column.integer("width_mm"),
                Column.integer("depth_mm"),
                Column.integer("height_mm"),
                Column.bigint("taste_id"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "product_review",
                Column.identityBigint("review_id"),
                Column.bigint("member_id"),
                Column.bigint("product_id"),
                Column.integer("rating"),
                Column.varchar("title", 255),
                Column.varchar("body", 4000),
                Column.bool("published"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "product_storage_attributes",
                Column.bigint("product_id"),
                Column.bigint("usage_id"),
                Column.bigint("taste_id"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "product_variants",
                Column.identityBigint("product_variant_id"),
                Column.bigint("product_id"),
                Column.varchar("product_code", 32),
                Column.bigint("color_id"),
                Column.decimal("unit_price", 12, 0),
                Column.integer("stock_quantity"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "products",
                Column.identityBigint("product_id"),
                Column.varchar("product_name", 255),
                Column.varchar("category_id", 20),
                Column.varchar("description", 4000),
                Column.bool("assembly_available"),
                Column.decimal("assembly_fee", 12, 0),
                Column.bool("has_variation"),
                Column.bigint("variation_group_id"),
                Column.varchar("variation_name", 120),
                Column.utcTimestamp("sale_start_at"),
                Column.utcTimestamp("sale_end_at"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "recommended_related_products",
                Column.date("recommendation_date"),
                Column.bigint("source_product_id"),
                Column.smallint("rank"),
                Column.bigint("recommended_product_id"),
                Column.decimal("score", 10, 6),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "storage_tastes",
                Column.identityBigint("taste_id"),
                Column.varchar("display_name", 100),
                Column.integer("sort_order"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "storage_usages",
                Column.identityBigint("usage_id"),
                Column.varchar("display_name", 100),
                Column.integer("sort_order"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        add(tables, "tax_rates",
                Column.identityBigint("tax_rate_id"),
                Column.decimal("tax_rate_percent", 5, 2),
                Column.utcTimestamp("effective_start_at"),
                Column.utcTimestamp("effective_end_at"),
                Column.bool("is_active"),
                Column.utcTimestamp("created_at"),
                Column.utcTimestamp("updated_at"));

        if (tables.size() != 34 || tables.values().stream().mapToInt(List::size).sum() != 311) {
            throw new ExceptionInInitializerError("Db2移行列定義は34テーブル・311列である必要があります");
        }
        return Collections.unmodifiableMap(tables);
    }

    private static void add(Map<String, List<Column>> tables, String tableName, Column... columns) {
        List<Column> previous = tables.put(tableName, List.of(columns));
        if (previous != null) {
            throw new ExceptionInInitializerError("テーブル定義が重複しています: " + tableName);
        }
    }
}