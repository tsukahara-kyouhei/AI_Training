package jp.co.skig.officeorder.migration.transform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Real CSV data checks for the two representative wide business tables. */
class CsvDb2SampleDataValidationTest {

    private static final Path DATA_DIR = Path.of("sql/db2/migration/data");
    @Test
    void convertsAndValidatesEveryProductsCsvRecord() throws IOException {
        validateAllRows("products");
    }

    @Test
    void convertsAndValidatesEveryMembersCsvRecord() throws IOException {
        validateAllRows("members");
    }

    private static void validateAllRows(String table) throws IOException {
        Path csv = DATA_DIR.resolve(table + ".csv");
        assertTrue(Files.isRegularFile(csv), "CSVがありません: table=" + table + ", path=" + csv);

        List<List<CsvField>> records;
        try {
            records = parseCsv(Files.readString(csv, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException ex) {
            throw new AssertionError("CSV構文エラー: table=" + table + ", file=" + csv + ": " + ex.getMessage(), ex);
        }
        assertFalse(records.isEmpty(), "CSVにヘッダーがありません: table=" + table);

        List<CsvDb2Converter.Column> columns = CsvDb2TableColumns.forTable(table);
        CsvDb2Converter.Column textColumn = columns.stream()
            .filter(column -> column.kind() == CsvDb2Converter.Kind.VARCHAR
                || column.kind() == CsvDb2Converter.Kind.CHAR
                || column.kind() == CsvDb2Converter.Kind.JSON
                || column.kind() == CsvDb2Converter.Kind.CLOB)
            .findFirst()
            .orElseThrow(() -> new AssertionError("文字列列定義がありません: table=" + table));
        assertEquals("", CsvDb2Converter.convert("", textColumn),
            "空文字はSQL NULLに変換してはいけません: table=" + table);
        assertNull(CsvDb2Converter.convert(CsvDb2Converter.NULL_MARKER, textColumn),
            "未引用のNULLマーカーはSQL NULLに変換してください: table=" + table);

        List<String> header = records.getFirst().stream().map(CsvField::value).toList();
        List<String> expected = columns.stream().map(CsvDb2Converter.Column::name).toList();
        assertEquals(expected.size(), header.size(), "ヘッダー列数不一致: table=" + table);
        assertEquals(expected, header, "ヘッダー/Column順序不一致: table=" + table);

        int dataRows = 0;
        int nullFields = 0;
        int emptyFields = 0;
        int trueFields = 0;
        int falseFields = 0;
        int numericFields = 0;
        int decimalFields = 0;
        int dateFields = 0;
        int utcTimestampFields = 0;
        int textFields = 0;

        for (int recordIndex = 1; recordIndex < records.size(); recordIndex++) {
            int csvRow = recordIndex + 1; // Header is row 1; record numbering remains correct with embedded newlines.
            List<CsvField> row = records.get(recordIndex);
            assertEquals(columns.size(), row.size(),
                    "CSV列数不一致: table=" + table + ", row=" + csvRow
                            + ", expected=" + columns.size() + ", actual=" + row.size());

            for (int columnIndex = 0; columnIndex < columns.size(); columnIndex++) {
                CsvDb2Converter.Column column = columns.get(columnIndex);
                CsvField field = row.get(columnIndex);
                try {
                    Object converted = CsvDb2Converter.convert(field.value(), column, field.quoted());
                    if (field.value().equals(CsvDb2Converter.NULL_MARKER) && !field.quoted()) {
                        assertEquals(null, converted);
                        nullFields++;
                    } else {
                        if (field.value().isEmpty()) {
                            assertEquals("", converted, "空文字はSQL NULLに変換してはいけません");
                            emptyFields++;
                        } else if (column.kind() == CsvDb2Converter.Kind.BOOLEAN) {
                            if (field.value().equals("t")) {
                                assertEquals(Boolean.TRUE, converted);
                                trueFields++;
                            } else if (field.value().equals("f")) {
                                assertEquals(Boolean.FALSE, converted);
                                falseFields++;
                            }
                        }
                        switch (column.kind()) {
                            case BIGINT, INTEGER, SMALLINT, DECIMAL -> numericFields++;
                            case DATE -> dateFields++;
                            case UTC_TIMESTAMP -> utcTimestampFields++;
                            case CHAR, VARCHAR, CLOB, JSON -> textFields++;
                            case BOOLEAN, TIMESTAMP -> {
                                // Each value is already parsed/validated by convert above.
                            }
                        }
                    }
                    if (!(field.value().equals(CsvDb2Converter.NULL_MARKER) && !field.quoted())) {
                        if (column.kind() == CsvDb2Converter.Kind.DECIMAL) {
                            decimalFields++;
                        }
                    }
                } catch (RuntimeException | AssertionError ex) {
                    String reason = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                    throw new AssertionError("CSV値の変換/検証に失敗: table=" + table
                            + ", row=" + csvRow
                            + ", column=" + column.name()
                            + ", type=" + column.kind()
                            + ", reason=" + reason
                            + " (入力値は個人情報保護のため表示しません)", ex);
                }
            }
            dataRows++;
        }

        assertTrue(dataRows > 0, "検証対象データ行がありません: table=" + table);
        assertTrue(nullFields > 0, "NULLマーカーの実データがありません: table=" + table);
        assertTrue(trueFields > 0 && falseFields > 0,
                "t/fの両方を実データで検証できません: table=" + table);
        assertTrue(numericFields > 0, "数値列のデータがありません: table=" + table);
        if (table.equals("products")) {
            assertTrue(decimalFields > 0, "DECIMAL列のデータがありません: table=" + table);
        } else {
            assertEquals(0, decimalFields, "DDLにないDECIMAL列が定義されています: table=" + table);
        }
        if (table.equals("members")) {
            assertTrue(dateFields > 0, "DATE列のデータがありません: table=" + table);
        } else {
            assertEquals(0, dateFields, "DDLにないDATE列が定義されています: table=" + table);
        }
        assertTrue(utcTimestampFields > 0, "UTC_TIMESTAMP列のデータがありません: table=" + table);
        assertTrue(textFields > 0, "文字列列のデータがありません: table=" + table);
    }

    /** Minimal strict RFC 4180 reader; preserves whether each field was quoted. */
    private static List<List<CsvField>> parseCsv(String csv) {
        List<List<CsvField>> records = new ArrayList<>();
        List<CsvField> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean quoted = false;
        boolean afterQuote = false;
        boolean fieldStarted = false;
        boolean recordStarted = false;

        for (int i = 0; i < csv.length(); i++) {
            char current = csv.charAt(i);
            if (inQuotes) {
                if (current == '"') {
                    if (i + 1 < csv.length() && csv.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                        afterQuote = true;
                    }
                } else {
                    field.append(current);
                }
                continue;
            }

            if (afterQuote && current != ',' && current != '\r' && current != '\n') {
                throw csvSyntax("閉じ引用符の後に不正な文字があります", i);
            }
            if (!fieldStarted && current == '"') {
                inQuotes = true;
                quoted = true;
                fieldStarted = true;
                recordStarted = true;
            } else if (current == ',') {
                row.add(new CsvField(field.toString(), quoted));
                field.setLength(0);
                quoted = false;
                afterQuote = false;
                fieldStarted = false;
                recordStarted = true;
            } else if (current == '\r' || current == '\n') {
                row.add(new CsvField(field.toString(), quoted));
                records.add(List.copyOf(row));
                row.clear();
                field.setLength(0);
                quoted = false;
                afterQuote = false;
                fieldStarted = false;
                recordStarted = false;
                if (current == '\r' && i + 1 < csv.length() && csv.charAt(i + 1) == '\n') {
                    i++;
                }
            } else {
                if (current == '"') {
                    throw csvSyntax("引用符がフィールド先頭以外にあります", i);
                }
                field.append(current);
                fieldStarted = true;
                recordStarted = true;
            }
        }

        if (inQuotes) {
            throw csvSyntax("引用符が閉じていません", csv.length());
        }
        if (recordStarted || !row.isEmpty() || field.length() > 0 || afterQuote) {
            row.add(new CsvField(field.toString(), quoted));
            records.add(List.copyOf(row));
        }
        return List.copyOf(records);
    }

    private static IllegalArgumentException csvSyntax(String reason, int offset) {
        return new IllegalArgumentException(reason + ", offset=" + offset);
    }

    private record CsvField(String value, boolean quoted) {
    }
}