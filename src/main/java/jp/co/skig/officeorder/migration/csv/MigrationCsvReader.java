package jp.co.skig.officeorder.migration.csv;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PushbackInputStream;
import java.io.Reader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/**
 * PostgreSQL移行用CSVをUTF-8で読み取り、各データ行を順次処理する。
 *
 * <p>値はCSVから読み取った文字列のまま渡す。NULLマーカーの {@code \N} と
 * 空文字の解釈は、後続の変換処理に委ねる。
 */
@Component
public class MigrationCsvReader {

    private static final byte[] UTF_8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(false)
            .setIgnoreSurroundingSpaces(false)
            .setTrim(false)
            .get();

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

        var decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try (PushbackInputStream input = new PushbackInputStream(Files.newInputStream(csvPath), UTF_8_BOM.length)) {
            byte[] prefix = input.readNBytes(UTF_8_BOM.length);
            if (!Arrays.equals(prefix, UTF_8_BOM)) {
                input.unread(prefix);
            }

            try (Reader reader = new BufferedReader(new InputStreamReader(input, decoder));
                    CSVParser parser = CSV_FORMAT.parse(reader)) {
                List<String> headers = parser.getHeaderNames();
                validateHeaders(csvPath, headers);

                long recordNumber = 0;
                for (CSVRecord record : parser) {
                    if (!record.isConsistent()) {
                        throw new IOException("CSV record " + (recordNumber + 1)
                                + " has " + record.size() + " fields; expected " + headers.size()
                                + " in " + csvPath);
                    }

                    List<String> fields = new ArrayList<>(headers.size());
                    for (int i = 0; i < headers.size(); i++) {
                        fields.add(record.get(i));
                    }
                    recordNumber++;
                    rowConsumer.accept(new CsvRow(recordNumber, fields));
                }
                return new CsvReadResult(headers, recordNumber);
            }
        }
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
            if (!uniqueHeaders.add(header)) {
                throw new IOException("CSV contains a duplicate header in " + csvPath);
            }
        }
    }

    /**
     * CSVのデータ行。{@code fields} の順序は {@link CsvReadResult#headers()} と一致する。
     *
     * @param recordNumber ヘッダーを除いた1始まりのレコード番号
     * @param fields CSVから読み取った文字列値
     */
    public record CsvRow(long recordNumber, List<String> fields) {
        public CsvRow {
            fields = List.copyOf(fields);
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
