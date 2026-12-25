package jp.co.skig.officeorder.migration.csv;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationCsvReaderTest {

    @TempDir
    Path tempDir;

    private final MigrationCsvReader reader = new MigrationCsvReader();

    @Test
    void readCsvWithUtf8BomRemovesBomFromFirstHeader() throws Exception {
        Path csv = tempDir.resolve("with-bom.csv");
        Files.writeString(csv, "\uFEFFid,name\n1,Alice\n", StandardCharsets.UTF_8);
        List<MigrationCsvReader.CsvRow> rows = new ArrayList<>();

        MigrationCsvReader.CsvReadResult result = reader.read(csv, rows::add);

        assertEquals(List.of("id", "name"), result.headers());
        assertEquals(List.of("1", "Alice"), rows.get(0).fields());
        assertEquals(1, result.recordCount());
    }

    @Test
    void readCsvWithoutUtf8BomKeepsFirstHeaderUnchanged() throws Exception {
        Path csv = tempDir.resolve("without-bom.csv");
        Files.writeString(csv, "id,name\n1,Alice\n", StandardCharsets.UTF_8);

        MigrationCsvReader.CsvReadResult result = reader.read(csv, row -> {
        });

        assertEquals(List.of("id", "name"), result.headers());
        assertEquals(1, result.recordCount());
    }

    @Test
    void readStreamsQuotedMultilineRowsAndPreservesEmptyAndNullMarker() throws Exception {
        Path csv = tempDir.resolve("sample.csv");
        Files.writeString(csv,
                "id,name,notes,empty,spaces,null_value\r\n"
                        + "1,\"A, B\",\"line one\nline two\",,  kept  ,\\N\r\n"
                        + "2,\"quoted \"\"name\"\"\",plain,value,  exact  ,\\N\r\n",
                StandardCharsets.UTF_8);
        List<MigrationCsvReader.CsvRow> rows = new ArrayList<>();

        MigrationCsvReader.CsvReadResult result = reader.read(csv, rows::add);

        assertEquals(List.of("id", "name", "notes", "empty", "spaces", "null_value"), result.headers());
        assertEquals(2, result.recordCount());
        assertEquals(1, rows.get(0).recordNumber());
        assertEquals(List.of("1", "A, B", "line one\nline two", "", "  kept  ", "\\N"), rows.get(0).fields());
        assertEquals(List.of("2", "quoted \"name\"", "plain", "value", "  exact  ", "\\N"), rows.get(1).fields());
    }

    @Test
    void readHeaderOnlyCsvReturnsZeroRows() throws Exception {
        Path csv = tempDir.resolve("header-only.csv");
        Files.writeString(csv, "id,name\n", StandardCharsets.UTF_8);

        MigrationCsvReader.CsvReadResult result = reader.read(csv, row -> {
            throw new AssertionError("A header-only CSV must not produce data rows");
        });

        assertEquals(List.of("id", "name"), result.headers());
        assertEquals(0, result.recordCount());
    }

    @Test
    void readMissingFileThrowsNoSuchFileException() {
        Path csv = tempDir.resolve("missing.csv");

        assertThrows(NoSuchFileException.class, () -> reader.read(csv, row -> {
        }));
    }

    @Test
    void readRejectsRowsWithDifferentFieldCount() throws Exception {
        Path csv = tempDir.resolve("invalid.csv");
        Files.writeString(csv, "id,name\n1\n", StandardCharsets.UTF_8);

        IOException exception = assertThrows(IOException.class, () -> reader.read(csv, row -> {
        }));

        assertTrue(exception.getMessage().contains("record 1"));
    }
}
