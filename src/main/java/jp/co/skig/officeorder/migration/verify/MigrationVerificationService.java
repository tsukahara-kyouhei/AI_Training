package jp.co.skig.officeorder.migration.verify;

import java.io.IOException;
import java.io.PushbackReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

import jp.co.skig.officeorder.migration.transform.CsvDb2Converter;
import jp.co.skig.officeorder.migration.transform.CsvDb2Converter.Column;
import jp.co.skig.officeorder.migration.transform.CsvDb2Converter.Kind;
import jp.co.skig.officeorder.migration.transform.CsvDb2TableColumns;

/** PostgreSQL CSVとDb2移行先の件数・行データを照合するサービス。 */
public final class MigrationVerificationService {

    private static final Pattern SAFE_IDENTIFIER = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,127}");
    private final String schemaName;

    /** 接続のCURRENT SCHEMA配下を検証する。 */
    public MigrationVerificationService() {
        this.schemaName = null;
    }

    /** 指定スキーマ配下を検証する。 */
    public MigrationVerificationService(String schemaName) {
        if (schemaName == null || !SAFE_IDENTIFIER.matcher(schemaName).matches()) {
            throw new IllegalArgumentException("Db2スキーマ名が不正です");
        }
        this.schemaName = schemaName;
    }

    /** CSVレコード件数とDb2のCOUNT(*)を比較する。差分はDb2件数 - CSV件数。 */
    public CountResult verifyCount(Connection connection, String tableName, Path csvFile)
            throws SQLException, IOException {
        Objects.requireNonNull(connection, "connection");
        String table = canonicalTable(tableName);
        long csvCount = countCsvRecords(csvFile, table);
        String sql = "SELECT COUNT(*) FROM " + qualifiedTable(table);
        try (PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new SQLException("Db2 COUNT(*)が行を返しません: table=" + table);
            }
            long db2Count = resultSet.getLong(1);
            return new CountResult(table, csvCount, db2Count, db2Count - csvCount);
        }
    }

    /**
     * 列比較用SELECT文を生成する。orderByColumnsはCSVの抽出順と同じ列・順序を指定する。
     * DB識別子はColumnレジストリの許可リストからのみ採用する。
     */
    public String selectRowsSql(String tableName, List<String> orderByColumns) {
        String table = canonicalTable(tableName);
        List<Column> columns = CsvDb2TableColumns.forTable(table);
        if (orderByColumns == null || orderByColumns.isEmpty()) {
            throw new IllegalArgumentException("CSV抽出順に対応するORDER BY列を指定してください");
        }
        List<String> allowed = columns.stream().map(Column::name).toList();
        List<String> order = orderByColumns.stream()
                .map(name -> name == null ? "" : name.toLowerCase(Locale.ROOT))
                .toList();
        if (order.stream().anyMatch(name -> !allowed.contains(name))
                || new HashSet<>(order).size() != order.size()) {
            throw new IllegalArgumentException("ORDER BY列は重複のない定義済み列を指定してください");
        }
        String selectList = String.join(", ", columns.stream()
                .map(column -> quoteIdentifier(column.name().toUpperCase(Locale.ROOT))).toList());
        String orderList = String.join(", ", order.stream()
                .map(name -> quoteIdentifier(name.toUpperCase(Locale.ROOT))).toList());
        return "SELECT " + selectList + " FROM " + qualifiedTable(table) + " ORDER BY " + orderList;
    }

    /**
     * CSVとDb2 ResultSetを列単位で比較する。
     * ResultSetはCSVと同じ決定的な順序（CSV抽出SQLのORDER BYと同一）で取得してください。
     * SELECT対象列はCsvDb2TableColumnsの全列順と一致させてください。
     */
    public RowComparison compareRows(String tableName, Path csvFile, ResultSet db2Rows)
            throws IOException, SQLException {
        Objects.requireNonNull(db2Rows, "db2Rows");
        String table = canonicalTable(tableName);
        List<Column> columns = CsvDb2TableColumns.forTable(table);
        List<Mismatch> mismatches = new ArrayList<>();
        long comparedRows = 0;
        long differingRows = 0;

        try (CsvRecordReader reader = new CsvRecordReader(csvFile)) {
            validateHeader(table, reader.readRecord(), columns);
            List<CsvField> csvRow;
            while ((csvRow = reader.readRecord()) != null) {
                long csvRecordNumber = comparedRows + 2; // Header is record 1.
                if (csvRow.size() != columns.size()) {
                    throw new IOException("CSV列数不一致: table=" + table + ", record=" + csvRecordNumber
                            + ", expected=" + columns.size() + ", actual=" + csvRow.size());
                }
                if (!db2Rows.next()) {
                    differingRows++;
                    mismatches.add(new Mismatch(table, csvRecordNumber, null,
                            "CSVレコードが存在", "Db2行なし", "Db2に対応する行がありません"));
                    comparedRows++;
                    continue;
                }

                boolean rowDiffers = false;
                for (int i = 0; i < columns.size(); i++) {
                    Column column = columns.get(i);
                    CsvField field = csvRow.get(i);
                    Object expected;
                    Object actual;
                    try {
                        expected = CsvDb2Converter.convert(field.value(), column, field.quoted());
                    } catch (RuntimeException ex) {
                        throw new IOException("CSV値変換エラー: table=" + table + ", record=" + csvRecordNumber
                                + ", column=" + column.name() + ", type=" + column.kind()
                                + ", reason=" + ex.getMessage() + " (入力値は表示しません)", ex);
                    }
                    actual = normalizeDb2Value(db2Rows.getObject(i + 1), column);
                    if (!equivalent(expected, actual, column.kind())) {
                        rowDiffers = true;
                        mismatches.add(new Mismatch(table, csvRecordNumber, column.name(),
                                display(expected), display(actual), "値が一致しません"));
                    }
                }
                if (rowDiffers) {
                    differingRows++;
                }
                comparedRows++;
            }
        }

        long extraDb2Rows = 0;
        while (db2Rows.next()) {
            extraDb2Rows++;
            differingRows++;
            mismatches.add(new Mismatch(table, comparedRows + extraDb2Rows + 1, null,
                    "Db2に対応行なし", "Db2行が存在", "CSVに存在しないDb2行があります"));
        }
        return new RowComparison(table, comparedRows, differingRows, mismatches);
    }

    /** 件数と、呼び出し側でCSVと同じ順序にしたDb2行をまとめて検証する。 */
    public VerificationReport verify(String tableName, Path csvFile, Connection connection, ResultSet orderedDb2Rows)
            throws IOException, SQLException {
        CountResult count = verifyCount(connection, tableName, csvFile);
        RowComparison rows = compareRows(tableName, csvFile, orderedDb2Rows);
        return new VerificationReport(count, rows);
    }

    private long countCsvRecords(Path csvFile, String table) throws IOException {
        Objects.requireNonNull(csvFile, "csvFile");
        List<Column> columns = CsvDb2TableColumns.forTable(table);
        long dataRows = 0;
        try (CsvRecordReader reader = new CsvRecordReader(csvFile)) {
            validateHeader(table, reader.readRecord(), columns);
            List<CsvField> row;
            while ((row = reader.readRecord()) != null) {
                if (row.size() != columns.size()) {
                    throw new IOException("CSV列数不一致: table=" + table + ", record=" + (dataRows + 2)
                            + ", expected=" + columns.size() + ", actual=" + row.size());
                }
                dataRows++;
            }
        }
        return dataRows;
    }

    private static void validateHeader(String table, List<CsvField> header, List<Column> columns)
            throws IOException {
        if (header == null) {
            throw new IOException("CSVヘッダーがありません: table=" + table);
        }
        List<String> expected = columns.stream().map(Column::name).toList();
        List<String> actual = header.stream().map(CsvField::value).toList();
        if (!expected.equals(actual)) {
            throw new IOException("CSVヘッダー/列定義不一致: table=" + table
                    + ", expected=" + expected + ", actual=" + actual);
        }
    }

    private static String canonicalTable(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("テーブル名を指定してください");
        }
        CsvDb2TableColumns.forTable(tableName);
        return tableName.toLowerCase(Locale.ROOT);
    }

    private String qualifiedTable(String table) {
        String tableIdentifier = quoteIdentifier(table.toUpperCase(Locale.ROOT));
        return schemaName == null ? tableIdentifier
                : quoteIdentifier(schemaName) + "." + tableIdentifier;
    }

    private static String quoteIdentifier(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }

    private static Object normalizeDb2Value(Object value, Column column) throws SQLException {
        if (value == null) {
            return null;
        }
        return switch (column.kind()) {
            case BIGINT, INTEGER, SMALLINT -> value;
            case DECIMAL -> value instanceof java.math.BigDecimal decimal
                    ? decimal
                    : new java.math.BigDecimal(value.toString());
            case BOOLEAN -> value;
            case DATE -> value instanceof java.sql.Date date ? date.toLocalDate()
                    : value instanceof LocalDate date ? date : LocalDate.parse(value.toString());
            case TIMESTAMP, UTC_TIMESTAMP -> value instanceof java.sql.Timestamp timestamp
                    ? timestamp.toLocalDateTime()
                    : value instanceof LocalDateTime dateTime ? dateTime : LocalDateTime.parse(value.toString());
            case CHAR, VARCHAR, JSON -> value.toString();
            case CLOB -> value instanceof java.sql.Clob clob
                    ? clob.getSubString(1, Math.toIntExact(clob.length()))
                    : value.toString();
        };
    }

    private static boolean equivalent(Object expected, Object actual, Kind kind) {
        if (expected == null || actual == null) {
            return expected == actual;
        }
        if (kind == Kind.DECIMAL || expected instanceof Number && actual instanceof Number) {
            return new java.math.BigDecimal(expected.toString())
                    .compareTo(new java.math.BigDecimal(actual.toString())) == 0;
        }
        return expected.equals(actual);
    }

    private static String display(Object value) {
        return value == null ? "<SQL NULL>" : String.valueOf(value);
    }

    public record CountResult(String tableName, long csvCount, long db2Count, long difference) {
        public boolean matches() {
            return difference == 0;
        }
    }

    public record Mismatch(String tableName, long csvRecordNumber, String columnName,
            String expectedValue, String actualValue, String reason) {
    }

    public record RowComparison(String tableName, long comparedRows, long differingRows,
            List<Mismatch> mismatches) {
        public RowComparison {
            mismatches = List.copyOf(mismatches);
        }

        public boolean matches() {
            return differingRows == 0 && mismatches.isEmpty();
        }
    }

    public record VerificationReport(CountResult count, RowComparison rows) {
        public boolean matches() {
            return mismatches().isEmpty();
        }

        public List<Mismatch> mismatches() {
            List<Mismatch> all = new ArrayList<>(rows.mismatches());
            if (!count.matches()) {
                all.add(0, new Mismatch(count.tableName(), 0, "$COUNT",
                        Long.toString(count.csvCount()), Long.toString(count.db2Count()),
                        "CSV件数とDb2件数が一致しません"));
            }
            return List.copyOf(all);
        }
    }

    private record CsvField(String value, boolean quoted) {
    }

    /**
     * RFC 4180-compatible streaming reader that preserves quoting and embedded
     * newlines.
     */
    private static final class CsvRecordReader implements AutoCloseable {
        private final PushbackReader reader;
        private boolean eof;
        private long characterOffset;

        private CsvRecordReader(Path path) throws IOException {
            reader = new PushbackReader(Files.newBufferedReader(path, StandardCharsets.UTF_8), 1);
        }

        private List<CsvField> readRecord() throws IOException {
            if (eof) {
                return null;
            }
            List<CsvField> fields = new ArrayList<>();
            StringBuilder field = new StringBuilder();
            boolean inQuotes = false;
            boolean quoted = false;
            boolean afterQuote = false;
            boolean fieldStarted = false;
            boolean recordStarted = false;

            while (true) {
                int next = reader.read();
                if (next < 0) {
                    eof = true;
                    if (inQuotes) {
                        throw syntax("引用符が閉じていません");
                    }
                    if (!recordStarted && fields.isEmpty() && field.isEmpty() && !afterQuote) {
                        return null;
                    }
                    fields.add(new CsvField(field.toString(), quoted));
                    return List.copyOf(fields);
                }
                characterOffset++;
                char ch = (char) next;

                if (inQuotes) {
                    if (ch == '"') {
                        int escaped = reader.read();
                        if (escaped == '"') {
                            characterOffset++;
                            field.append('"');
                        } else {
                            inQuotes = false;
                            afterQuote = true;
                            if (escaped >= 0) {
                                reader.unread(escaped);
                            }
                        }
                    } else {
                        field.append(ch);
                    }
                    continue;
                }

                if (afterQuote && ch != ',' && ch != '\r' && ch != '\n') {
                    throw syntax("閉じ引用符の後に不正な文字があります");
                }
                if (!fieldStarted && ch == '"') {
                    inQuotes = true;
                    quoted = true;
                    fieldStarted = true;
                    recordStarted = true;
                } else if (ch == ',') {
                    fields.add(new CsvField(field.toString(), quoted));
                    field.setLength(0);
                    quoted = false;
                    afterQuote = false;
                    fieldStarted = false;
                    recordStarted = true;
                } else if (ch == '\r' || ch == '\n') {
                    if (ch == '\r') {
                        int lineFeed = reader.read();
                        if (lineFeed == '\n') {
                            characterOffset++;
                        } else if (lineFeed >= 0) {
                            reader.unread(lineFeed);
                        }
                    }
                    fields.add(new CsvField(field.toString(), quoted));
                    return List.copyOf(fields);
                } else {
                    if (ch == '"') {
                        throw syntax("引用符がフィールド先頭以外にあります");
                    }
                    field.append(ch);
                    fieldStarted = true;
                    recordStarted = true;
                }
            }
        }

        private IOException syntax(String reason) {
            return new IOException(reason + ", characterOffset=" + characterOffset);
        }

        @Override
        public void close() throws IOException {
            reader.close();
        }
    }
}
