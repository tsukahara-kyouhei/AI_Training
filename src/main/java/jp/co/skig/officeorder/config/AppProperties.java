package jp.co.skig.officeorder.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * `app.*` 配下の独自設定を束ねる型付き設定クラス。
 *
 * <p>
 * アプリ固有の設定値を {@code @Value} で点在させず、
 * ここへ集約して型安全に参照できるようにする。
 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    /** アプリ標準のタイムゾーン。 */
    private String timeZone = "Asia/Tokyo";

    /** Cookie関連設定。 */
    private final Cookie cookie = new Cookie();

    /** バッチ関連設定。 */
    private final Batch batch = new Batch();

    /** メール関連設定。 */
    private final Mail mail = new Mail();

    /** データ移行関連設定 */
    private final Migration migration = new Migration();

    /**
     * アプリ標準のタイムゾーンを返す。
     *
     * @return タイムゾーンID
     */
    public String getTimeZone() {
        return timeZone;
    }

    /**
     * アプリ標準のタイムゾーンを設定する。
     *
     * @param timeZone タイムゾーンID
     */
    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    /**
     * Cookie関連設定を返す。
     *
     * @return Cookie関連設定
     */
    public Cookie getCookie() {
        return cookie;
    }

    /**
     * バッチ関連設定を返す。
     *
     * @return バッチ関連設定
     */
    public Batch getBatch() {
        return batch;
    }

    /**
     * メール関連設定を返す。
     *
     * @return メール関連設定
     */
    public Mail getMail() {
        return mail;
    }

    /**
     * データ移行関連設定を返す。
     * 
     * @return データ移行関連設定
     */
    public Migration getMigration() {
        return migration;
    }

    /**
     * Cookie関連の独自設定。
     */
    public static class Cookie {

        /** カートCookie関連設定。 */
        private final Cart cart = new Cart();

        /**
         * カートCookie関連設定を返す。
         *
         * @return カートCookie関連設定
         */
        public Cart getCart() {
            return cart;
        }

        /**
         * カートCookie関連の設定。
         */
        public static class Cart {

            /** Secure属性の付与方針。 */
            private String secureMode = "auto";

            /**
             * Secure属性の付与方針を返す。
             *
             * @return Secure属性の付与方針
             */
            public String getSecureMode() {
                return secureMode;
            }

            /**
             * Secure属性の付与方針を設定する。
             *
             * @param secureMode Secure属性の付与方針
             */
            public void setSecureMode(String secureMode) {
                this.secureMode = secureMode;
            }
        }
    }

    /**
     * バッチ関連の独自設定。
     */
    public static class Batch {

        /** 毎時実行の cron 式。 */
        private String hourlyCron = "0 0 * * * *";

        /**
         * 毎時実行の cron 式を返す。
         *
         * @return cron式
         */
        public String getHourlyCron() {
            return hourlyCron;
        }

        /**
         * 毎時実行の cron 式を設定する。
         *
         * @param hourlyCron cron式
         */
        public void setHourlyCron(String hourlyCron) {
            this.hourlyCron = hourlyCron;
        }
    }

    /**
     * メール関連の独自設定。
     */
    public static class Mail {

        /** 送信元メールアドレス。 */
        private String from = "no-reply@office-order.local";

        /** 返信先メールアドレス。 */
        private String replyTo = "support@office-order.local";

        /** サイトURL。 */
        private String siteUrl = "http://localhost:8080/";

        /** 問い合わせ先メールアドレス。 */
        private String contactEmail = "support@office-order.local";

        /**
         * 送信元メールアドレスを返す。
         *
         * @return 送信元メールアドレス
         */
        public String getFrom() {
            return from;
        }

        /**
         * 送信元メールアドレスを設定する。
         *
         * @param from 送信元メールアドレス
         */
        public void setFrom(String from) {
            this.from = from;
        }

        /**
         * 返信先メールアドレスを返す。
         *
         * @return 返信先メールアドレス
         */
        public String getReplyTo() {
            return replyTo;
        }

        /**
         * 返信先メールアドレスを設定する。
         *
         * @param replyTo 返信先メールアドレス
         */
        public void setReplyTo(String replyTo) {
            this.replyTo = replyTo;
        }

        /**
         * サイトURLを返す。
         *
         * @return サイトURL
         */
        public String getSiteUrl() {
            return siteUrl;
        }

        /**
         * サイトURLを設定する。
         *
         * @param siteUrl サイトURL
         */
        public void setSiteUrl(String siteUrl) {
            this.siteUrl = siteUrl;
        }

        /**
         * 問い合わせ先メールアドレスを返す。
         *
         * @return 問い合わせ先メールアドレス
         */
        public String getContactEmail() {
            return contactEmail;
        }

        /**
         * 問い合わせ先メールアドレスを設定する。
         *
         * @param contactEmail 問い合わせ先メールアドレス
         */
        public void setContactEmail(String contactEmail) {
            this.contactEmail = contactEmail;
        }
    }

    /**
     * データ移行関連の独自設定
     */
    public static class Migration {

        /** 移行元CSVファイルの配置ディレクトリ。 */
        private String csvDir = "sql/db2/migration/data";

        /** 検証用抽出SQLの配置ディレクトリ。 */
        private String exportTableDir = "sql/db2/migration/export/tables";

        /** Db2登録用INSERT SQLの配置ディレクトリ。 */
        private String insertSqlDir = "sql/db2/migration/load/jdbc/insert";

        /** DDLファイルの配置ディレクトリ。 */
        private String ddlDir = "sql/db2/schema";

        /** 移行先のDb2スキーマ名。 */
        private String targetSchema = "DB2INST1";

        /** サービス層でまとめて処理するバッチサイズ。 */
        private int serviceBatchSize = 200;

        /** JDBCバッチ実行時のバッチサイズ。 */
        private int jdbcBatchSize = 200;

        /**
         * 移行元CSVファイルの配置ディレクトリを返す。
         * 
         * @return CSVディレクトリパス
         */
        public String getCsvDir() {
            return csvDir;
        }

        /**
         * 移行元CSVファイルの配置ディレクトリを設定する。
         * 
         * @param csvDir CSVディレクトリパス
         */
        public void setCsvDir(String csvDir) {
            this.csvDir = csvDir;
        }

        /**
         * 検証用抽出SQLの配置ディレクトリを返す。
         * 
         * @return 抽出SQLディレクトリパス
         */
        public String getExportTableDir() {
            return exportTableDir;
        }

        /**
         * 検証用抽出SQLの配置ディレクトリを設定する。
         * 
         * @param exportTableDir 抽出SQLディレクトリパス
         */
        public void setExportTableDir(String exportTableDir) {
            this.exportTableDir = exportTableDir;
        }

        /**
         * Db2登録用INSERT SQLの配置ディレクトリを返す。
         * 
         * @return INSERT SQLディレクトリパス
         */
        public String getInsertSqlDir() {
            return insertSqlDir;
        }

        /**
         * Db2登録用INASERT SQLの配置ディレクトリを設定する。
         * 
         * @param insertSqlDir INSERT SQLディレクトリパス
         */
        public void setInsertSqlDir(String insertSqlDir) {
            this.insertSqlDir = insertSqlDir;
        }

        /**
         * DDLファイルの配置ディレクトリを返す。
         * 
         * @return DDLディレクトリパス
         */
        public String getDdlDir() {
            return ddlDir;
        }

        /**
         * DDLファイルの配置ディレクトリを設定する。
         * 
         * @param ddlDir DDLディレクトリパス
         */
        public void setDdlDir(String ddlDir) {
            this.ddlDir = ddlDir;
        }

        /**
         * 移行先のDb2スキーマ名を返す。
         * 
         * @return スキーマ名
         */
        public String getTargetSchema() {
            return targetSchema;
        }

        /**
         * 移行先のDb2スキーマ名を設定する。
         * 
         * @param targetSchema スキーマ名
         */
        public void setTargetSchema(String targetSchema) {
            this.targetSchema = targetSchema;
        }

        /**
         * サービス層のバッチサイズを返す。
         * 
         * @return サービスバッチサイズ
         */
        public int getServiceBatchSize() {
            return serviceBatchSize;
        }

        /**
         * サービス層のバッチサイズを設定する。
         * 
         * @param serviceBatchSize サービスバッチサイズ
         */
        public void setServiceBatchSize(int serviceBatchSize) {
            this.serviceBatchSize = serviceBatchSize;
        }

        /**
         * JDBCバッチ実行時のバッチサイズを返す。
         * 
         * @return JDBCバッチサイズ
         */
        public int getJdbcBatchSize() {
            return jdbcBatchSize;
        }

        /**
         * JDBCバッチ実行時のバッチサイズを設定する。
         * 
         * @param jdbcBatchSize JDBCバッチサイズ
         */
        public void setJdbcBatchSize(int jdbcBatchSize) {
            this.jdbcBatchSize = jdbcBatchSize;
        }
    }
}
