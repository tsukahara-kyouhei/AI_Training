package jp.co.skig.officeorder.migration.csv;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PushbackInputStream;
import java.io.PushbackReader;
import java.io.Reader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import org.springframework.stereotype.Component;

/**
 * Db2移行用CSVをUTF-8で逐次読み取り、各データ行とフィールドの引用状態を提供する。
 *
 * <p>値はCSVから読み取った文字列のまま渡す。NULLマーカーの {@code \N} と
 * 空文字の解釈は後続の変換処理に委ね、引用状態は各データ行に保持する。
 */
@Component
public class MigrationCsvReader {

    private static final byte[] UTF_8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    /**
     * CSVを読み込み、ヘッダーとデータ行を返す。
     *
     * <p>行データは一度にメモリへ保持せず、CSV上のデータ行番号と値を
     * {@code rowConsumer} に順次渡す。
     *
     * @param csvPath CSVファイル
     * @param rowConsumer 読み込んだ各行の受け取り先
     * @return ヘッダーと読み込んだデータ行数
     * @throws IOException ファイルが読めない、CSV形式が不正、または行の列数が不一致の場合
     */
    public CsvReadResult read(Path csvPath, Consumer<CsvRow> rowConsumer) throws IOException {
        Objects.requireNonNull(csvPath, "csvPath must not be null");
        Objects.requireNonNull(rowConsumer, "rowConsumer must not be null");

        try (CsvCursor cursor = openCursor(csvPath)) {
            CsvRow row;
            while ((row = cursor.next()) != null) {
                rowConsumer.accept(row);
            }
            return new CsvReadResult(cursor.headers(), cursor.recordCount());
        }
    }

    /**
     * CSVを逐次読み込むカーソルを開く。引用状態も各行に保持する。
     *
     * @param csvPath CSVファイル
     * @return 開いたカーソル
     * @throws IOException ファイルが読めない、またはヘッダーが不正な場合
     */
    public CsvCursor openCursor(Path csvPath) throws IOException {
        Objects.requireNonNull(csvPath, "csvPath must not be null");

        var decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        PushbackInputStream input = new PushbackInputStream(Files.newInputStream(csvPath), UTF_8_BOM.length);
        Reader reader = null;
        try {
            byte[] prefix = input.readNBytes(UTF_8_BOM.length);
            if (!isUtf8Bom(prefix)) {
                input.unread(prefix);
            }

            reader = new BufferedReader(new InputStreamReader(input, decoder));
            return new CsvCursorImpl(csvPath, new PushbackReader(reader, 1));
        } catch (IOException | RuntimeException ex) {
            try {
                if (reader != null) {
                    reader.close();
                } else {
                    input.close();
                }
            } catch (IOException closeException) {
                ex.addSuppressed(closeException);
            }
            throw ex;
        }
    }

    private boolean isUtf8Bom(byte[] prefix) {
        if (prefix.length != UTF_8_BOM.length) {
            return false;
        }
        for (int i = 0; i < UTF_8_BOM.length; i++) {
            if (prefix[i] != UTF_8_BOM[i]) {
                return false;
            }
        }
        return true;
    }

    private void validateHeaders(Path csvPath, List<String> headers) throws IOException {
        if (headers.isEmpty()) {
            throw new IOException("CSV header is missing in " + csvPath);
        }

        Set<String> uniqueHeaders = new HashSet<>();
        for (String header : headers) {
            if (header == null || header.isBlank()) {
                throw new IOException("CSV contains an empty header in " + csvPath);
            }
            if (!uniqueHeaders.add(header.toLowerCase(Locale.ROOT))) {
                throw new IOException("CSV contains a duplicate header in " + csvPath);
            }
        }
    }

    public interface CsvCursor extends AutoCloseable {
        List<String> headers();

        CsvRow next() throws IOException;

        long recordCount();

        @Override
        void close() throws IOException;
    }

    private final class CsvCursorImpl implements CsvCursor {
        private final Path csvPath;
        private final PushbackReader reader;
        private final List<String> headers;
        private long recordNumber;
        private boolean closed;

        private CsvCursorImpl(Path csvPath, PushbackReader reader) throws IOException {
            this.csvPath = csvPath;
            this.reader = reader;
            ParsedRecord header = readRecord();
            this.headers = header == null ? List.of() : header.fields();
            validateHeaders(csvPath, headers);
        }

        @Override
        public List<String> headers() {
            return headers;
        }

        @Override
        public CsvRow next() throws IOException {
            if (closed) {
                throw new IOException("CSV cursor is closed: " + csvPath);
            }
            ParsedRecord record = readRecord();
            if (record == null) {
                return null;
            }
            if (record.fields().size() != headers.size()) {
                throw new IOException("CSV record " + (recordNumber + 1)
                        + " has " + record.fields().size() + " fields; expected " + headers.size()
                        + " in " + csvPath);
            }
            recordNumber++;
            return new CsvRow(recordNumber, record.fields(), record.quotedFields());
        }

        @Override
        public long recordCount() {
            return recordNumber;
        }

        private ParsedRecord readRecord() throws IOException {
            int current = reader.read();
            if (current == -1) {
                return null;
            }

            List<String> fields = new ArrayList<>();
            List<Boolean> quotedFields = new ArrayList<>();
            while (true) {
                boolean quoted = current == '"';
                StringBuilder field = new StringBuilder();
                int delimiter;

                if (quoted) {
                    delimiter = readQuotedField(field);
                } else {
                    delimiter = readUnquotedField(current, field);
                }

                fields.add(field.toString());
                quotedFields.add(quoted);

                if (delimiter == ',') {
                    current = reader.read();
                    if (current == -1) {
                        fields.add("");
                        quotedFields.add(false);
                        return new ParsedRecord(fields, quotedFields);
                    }
                    continue;
                }
                if (delimiter == '\r' || delimiter == '\n') {
                    consumeRecordTerminator(delimiter);
                }
                return new ParsedRecord(fields, quotedFields);
            }
        }

        private int readQuotedField(StringBuilder field) throws IOException {
            while (true) {
                int current = reader.read();
                if (current == -1) {
                    throw new IOException("CSV contains an unclosed quoted field in " + csvPath);
                }
                if (current != '"') {
                    field.append((char) current);
                    continue;
                }

                int next = reader.read();
                if (next == '"') {
                    field.append('"');
                    continue;
                }
                if (next == ',' || next == '\r' || next == '\n' || next == -1) {
                    return next;
                }
                throw new IOException("CSV contains an invalid character after a quoted field in " + csvPath);
            }
        }

        private int readUnquotedField(int current, StringBuilder field) throws IOException {
            while (current != ',' && current != '\r' && current != '\n' && current != -1) {
                if (current == '"') {
                    throw new IOException("CSV contains a quote inside an unquoted field in " + csvPath);
                }
                field.append((char) current);
                current = reader.read();
            }
            return current;
        }

        private void consumeRecordTerminator(int delimiter) throws IOException {
            if (delimiter != '\r') {
                return;
            }
            int next = reader.read();
            if (next != '\n' && next != -1) {
                reader.unread(next);
            }
        }

        @Override
        public void close() throws IOException {
            if (!closed) {
                closed = true;
                reader.close();
            }
        }
    }

    private record ParsedRecord(List<String> fields, List<Boolean> quotedFields) {
        private ParsedRecord {
            fields = List.copyOf(fields);
            quotedFields = List.copyOf(quotedFields);
        }
    }

    /**
     * CSVのデータ行。{@code fields} の順序は {@link CsvReadResult#headers()} と一致する。
     *
     * @param recordNumber ヘッダーを除いた1始まりのレコード番号
     * @param fields CSVから読み取った文字列値
     * @param quotedFields CSVフィールドごとの引用状態
     */
    public record CsvRow(long recordNumber, List<String> fields, List<Boolean> quotedFields) {
        public CsvRow(long recordNumber, List<String> fields) {
            this(recordNumber, fields, Collections.nCopies(fields.size(), false));
        }

        public CsvRow {
            fields = List.copyOf(fields);
            quotedFields = List.copyOf(quotedFields);
            if (fields.size() != quotedFields.size()) {
                throw new IllegalArgumentException("CSV fields and quote flags must have equal sizes");
            }
        }
    }

    /**
     * CSV読込結果。
     *
     * @param headers CSVヘッダー
     * @param recordCount 読み込んだデータ行数。ヘッダー行は含まない
     */
    public record CsvReadResult(List<String> headers, long recordCount) {
        public CsvReadResult {
            headers = List.copyOf(headers);
        }
    }
}
