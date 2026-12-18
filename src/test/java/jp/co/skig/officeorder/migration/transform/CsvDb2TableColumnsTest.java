package jp.co.skig.officeorder.migration.transform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvDb2TableColumnsTest {

    private static final Path INSERT_DIR = Path.of("sql/db2/migration/load/jdbc/insert");
    private static final Path CSV_DIR = Path.of("sql/db2/migration/data");
        private static final Path DDL_DIR = Path.of("sql/db2/schema");
    private static final Pattern INSERT = Pattern.compile(
            "(?is)INSERT\\s+INTO\\s+[^\\(]+\\((.*?)\\)\\s*VALUES\\s*\\((.*?)\\)");
    private static final Pattern COLUMN = Pattern.compile("[A-Z][A-Z0-9_]*");

    @Test
    void coversAll34InsertTemplatesAndCsvHeadersInExactOrder() throws IOException {
        Map<String, List<CsvDb2Converter.Column>> definitions = CsvDb2TableColumns.all();
        try (var insertFiles = Files.list(INSERT_DIR)) {
            List<Path> files = insertFiles.filter(path -> path.getFileName().toString().endsWith(".sql"))
                    .toList();
            assertEquals(34, files.size());
            assertEquals(34, definitions.size());

            for (Path insertFile : files) {
                String table = insertFile.getFileName().toString().replaceFirst("\\.sql$", "")
                        .toLowerCase(Locale.ROOT);
                var match = INSERT.matcher(Files.readString(insertFile, StandardCharsets.UTF_8));
                assertTrue(match.find(), "INSERT template parse failed: " + table);

                List<String> insertColumns = COLUMN.matcher(match.group(1)).results()
                        .map(MatchResult::group)
                        .map(name -> name.toLowerCase(Locale.ROOT))
                        .toList();
                int placeholders = (int) match.group(2).chars().filter(ch -> ch == '?').count();
                List<String> configuredColumns = CsvDb2TableColumns.forTable(table).stream()
                        .map(CsvDb2Converter.Column::name)
                        .toList();
                String header = Files.readString(CSV_DIR.resolve(table + ".csv"), StandardCharsets.UTF_8)
                        .lines().findFirst().orElseThrow(() -> new AssertionError("CSV header missing: " + table))
                        .replaceFirst("^\\uFEFF", "");
                List<String> csvColumns = Arrays.stream(header.split(",", -1)).toList();

                assertEquals(insertColumns, configuredColumns, "INSERT column order differs: " + table);
                assertEquals(insertColumns.size(), placeholders, "placeholder count differs: " + table);
                assertEquals(insertColumns, csvColumns, "CSV header differs: " + table);
            }
        }
    }

    @Test
    void hasExpectedIdentityCountAndTotalColumnCount() {
        assertEquals(34, CsvDb2TableColumns.tableNames().size());
        assertEquals(311, CsvDb2TableColumns.columnCount());
        long identityColumns = CsvDb2TableColumns.all().values().stream()
                .flatMap(List::stream)
                .filter(CsvDb2Converter.Column::identity)
                .count();
        assertEquals(21, identityColumns);
    }

        @Test
        void identityDefinitionsMatchDb2DdlColumnByColumn() throws IOException {
                Set<String> ddlIdentityColumns = new HashSet<>();
                Pattern table = Pattern.compile("(?is)CREATE\\s+TABLE\\s+([A-Z0-9_]+)\\s*\\((.*?)\\)\\s+IN\\s+");
                Pattern identity = Pattern.compile(
                                "(?im)^\\s*([A-Z0-9_]+)\\s+BIGINT\\s+GENERATED\\s+BY\\s+DEFAULT\\s+AS\\s+IDENTITY");
                try (var ddlFiles = Files.list(DDL_DIR)) {
                        for (Path ddlFile : ddlFiles.filter(path -> path.getFileName().toString().matches("0[1-7]_.*\\.sql"))
                                        .toList()) {
                                var tables = table.matcher(Files.readString(ddlFile, StandardCharsets.UTF_8));
                                while (tables.find()) {
                                        var identities = identity.matcher(tables.group(2));
                                        while (identities.find()) {
                                                ddlIdentityColumns.add(tables.group(1).toLowerCase(Locale.ROOT) + "."
                                                                + identities.group(1).toLowerCase(Locale.ROOT));
                                        }
                                }
                        }
                }

                Set<String> configuredIdentityColumns = new HashSet<>();
                CsvDb2TableColumns.all().forEach((tableName, columns) -> columns.stream()
                                .filter(CsvDb2Converter.Column::identity)
                                .forEach(column -> configuredIdentityColumns.add(tableName + "." + column.name())));
                assertEquals(ddlIdentityColumns, configuredIdentityColumns);
        }
}