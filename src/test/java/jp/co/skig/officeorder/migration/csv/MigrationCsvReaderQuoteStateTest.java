package jp.co.skig.officeorder.migration.csv;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationCsvReaderQuoteStateTest {

    @TempDir
    Path tempDir;

    private final MigrationCsvReader reader = new MigrationCsvReader();

    @Test
    void preservesQuotedNullMarkerEmptyAndCsvEscaping() throws Exception {
        MigrationCsvReader.CsvRow row = readOne(
                "null_unquoted,null_quoted,empty,comma,multiline,escaped_quote,tail\n"
                        + "\\N,\"\\N\",\"\",\"a,b\",\"line one\nline two\",\"say \"\"hi\"\"\",");

        assertEquals(List.of("\\N", "\\N", "", "a,b", "line one\nline two", "say \"hi\"", ""),
                row.fields());
        assertEquals(List.of(false, true, true, true, true, true, false), row.quotedFields());
        assertEquals(row.fields().size(), row.quotedFields().size());
    }

    @Test
    void acceptsCrlfLfAndCrRecordSeparators() throws Exception {
        for (String lineEnding : List.of("\r\n", "\n", "\r")) {
            MigrationCsvReader.CsvRow row = readOne("left,right" + lineEnding + "a,b" + lineEnding);
            assertEquals(List.of("a", "b"), row.fields());
        }
    }

    @Test
    void consumesLineTerminatorsAfterQuotedFieldsAndAcceptsQuotedFieldAtEof() throws Exception {
        for (String lineEnding : List.of("\n", "\r\n", "\r")) {
            Path csv = tempDir.resolve("quoted-ending-" + System.nanoTime() + ".csv");
            Files.writeString(csv,
                    "id,name" + lineEnding + "1,\"Alice\"" + lineEnding + "2,\"Bob\"",
                    StandardCharsets.UTF_8);

            List<MigrationCsvReader.CsvRow> rows = new java.util.ArrayList<>();
            MigrationCsvReader.CsvReadResult result = reader.read(csv, rows::add);

            assertEquals(2, result.recordCount());
            assertEquals(List.of("1", "Alice"), rows.get(0).fields());
            assertEquals(List.of("2", "Bob"), rows.get(1).fields());
            assertEquals(List.of(false, true), rows.get(0).quotedFields());
        }
    }

    @Test
    void handlesTrailingEmptyFieldAndImmutableRows() throws Exception {
        MigrationCsvReader.CsvRow row = readOne("first,last\nvalue,");
        assertEquals(List.of("value", ""), row.fields());
        assertEquals(List.of(false, false), row.quotedFields());

        assertThrows(UnsupportedOperationException.class, () -> row.fields().add("changed"));
        assertThrows(UnsupportedOperationException.class, () -> row.quotedFields().add(true));
        assertThrows(IllegalArgumentException.class,
                () -> new MigrationCsvReader.CsvRow(1, List.of("value"), List.of(false, true)));
    }

    @Test
    void acceptsBomAndPlainUtf8() throws Exception {
        Path withBom = tempDir.resolve("with-bom.csv");
        Files.writeString(withBom, "\uFEFFid,name\n1,Alice\n", StandardCharsets.UTF_8);
        Path plain = tempDir.resolve("plain.csv");
        Files.writeString(plain, "id,name\n1,Alice\n", StandardCharsets.UTF_8);

        assertEquals(List.of("id", "name"), readAll(withBom).headers());
        assertEquals(List.of("id", "name"), readAll(plain).headers());
    }

    @Test
    void rejectsMalformedCsvRecords() throws Exception {
        assertCsvRejected("id,name\n1,\"unfinished");
        assertCsvRejected("id,name\n1,\"closed\"x");
        assertCsvRejected("id,name\n1,bad\"quote");
        assertCsvRejected("id,name\n1");
    }

    @Test
    void rejectsEmptyCsvBlankHeadersAndDuplicateHeaders() throws Exception {
        assertCsvRejected("");
        assertCsvRejected("\n");
        assertCsvRejected(",name\n");
        assertCsvRejected("id,ID\n");
    }

    @Test
    void preservesExistingEmptyRecordBehavior() throws Exception {
        Path oneColumnCsv = tempDir.resolve("one-column-empty-record.csv");
        Files.writeString(oneColumnCsv, "value\n\n", StandardCharsets.UTF_8);
        List<MigrationCsvReader.CsvRow> rows = new java.util.ArrayList<>();

        assertEquals(1, reader.read(oneColumnCsv, rows::add).recordCount());
        assertEquals(List.of(""), rows.get(0).fields());
        assertEquals(List.of(false), rows.get(0).quotedFields());

        assertCsvRejected("first,second\n\n");
    }

    @Test
    void rejectsMalformedUtf8() throws Exception {
        Path csv = tempDir.resolve("invalid-utf8.csv");
        byte[] prefix = "id\n".getBytes(StandardCharsets.UTF_8);
        byte[] bytes = new byte[prefix.length + 2];
        System.arraycopy(prefix, 0, bytes, 0, prefix.length);
        bytes[prefix.length] = (byte) 0xC3;
        bytes[prefix.length + 1] = (byte) 0x28;
        Files.write(csv, bytes);

        assertThrows(IOException.class, () -> reader.read(csv, row -> {
        }));
    }

    @Test
    void streamsRowsWithoutRequiringWholeFileMaterialization() throws Exception {
        Path csv = tempDir.resolve("many-rows.csv");
        Files.writeString(csv, "id\n1\n2\n", StandardCharsets.UTF_8);

        try (MigrationCsvReader.CsvCursor cursor = reader.openCursor(csv)) {
            assertEquals(1, cursor.next().recordNumber());
            assertEquals(1, cursor.recordCount());
            assertEquals(2, cursor.next().recordNumber());
            assertEquals(2, cursor.recordCount());
            assertNull(cursor.next());
        }
    }

    @Test
    void cursorCloseIsIdempotentAndPreventsFurtherReads() throws Exception {
        Path csv = tempDir.resolve("close.csv");
        Files.writeString(csv, "id\n1\n", StandardCharsets.UTF_8);
        MigrationCsvReader.CsvCursor cursor = reader.openCursor(csv);

        cursor.close();
        cursor.close();
        assertThrows(IOException.class, cursor::next);
    }

    private MigrationCsvReader.CsvRow readOne(String csvText) throws Exception {
        Path csv = tempDir.resolve("single-" + System.nanoTime() + ".csv");
        Files.writeString(csv, csvText, StandardCharsets.UTF_8);
        try (MigrationCsvReader.CsvCursor cursor = reader.openCursor(csv)) {
            MigrationCsvReader.CsvRow row = cursor.next();
            assertTrue(row != null);
            return row;
        }
    }

    private MigrationCsvReader.CsvReadResult readAll(Path csv) throws Exception {
        return reader.read(csv, row -> {
        });
    }

    private void assertCsvRejected(String csvText) throws Exception {
        Path csv = tempDir.resolve("invalid-" + System.nanoTime() + ".csv");
        Files.writeString(csv, csvText, StandardCharsets.UTF_8);
        assertThrows(IOException.class, () -> reader.read(csv, row -> {
        }));
    }
}
