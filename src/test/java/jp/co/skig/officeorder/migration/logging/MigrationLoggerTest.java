package jp.co.skig.officeorder.migration.logging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.StandardOpenOption;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MigrationLoggerTest {

    @TempDir
    Path tempDir;

    @Test
    void createsAndOverwritesLogOnlyWhenMigrationStarts() throws Exception {
        Path logPath = tempDir.resolve("logs").resolve("migration.log");
        ByteArrayOutputStream console = new ByteArrayOutputStream();
        MigrationLogger logger = logger(logPath, console, new AtomicLong());

        assertFalse(Files.exists(logPath));
        logger.logMigrationStart();
        logger.logMigrationEnd();

        assertTrue(Files.exists(logPath));
        assertEquals(console.toString(StandardCharsets.UTF_8), Files.readString(logPath));
        assertTrue(Files.readString(logPath).contains("データ移行開始"));

        Files.writeString(logPath, "old run");
        logger.logMigrationStart();
        logger.logMigrationEnd();

        String secondRun = Files.readString(logPath);
        assertFalse(secondRun.contains("old run"));
        assertEquals(1, secondRun.lines().filter(line -> line.contains("データ移行開始")).count());
    }

    @Test
    void recordsTableAndMigrationCountsDurationsAndResult() throws Exception {
        Path logPath = tempDir.resolve("migration.log");
        ByteArrayOutputStream console = new ByteArrayOutputStream();
        AtomicLong nanos = new AtomicLong();
        MigrationLogger logger = logger(logPath, console, nanos);

        logger.logMigrationStart();
        nanos.addAndGet(1_000_000_000L);
        logger.logTableStart("colors");
        logger.logCsvReadCount("colors", 10);
        logger.logDb2InsertCount("colors", 10);
        nanos.addAndGet(2_000_000_000L);
        logger.logTableEnd("colors");
        logger.logMigrationEnd();

        String content = Files.readString(logPath);
        assertTrue(content.contains("colors CSV読込件数: 10"));
        assertTrue(content.contains("colors Db2登録件数: 10"));
        assertTrue(content.contains("colors 処理時間: 2秒"));
        assertTrue(content.contains("colors 移行結果: 成功"));
        assertTrue(content.contains("全体処理時間: 3秒"));
        assertTrue(content.contains("移行結果: 成功"));
        assertEquals(console.toString(StandardCharsets.UTF_8), content);
        assertTrue(content.lines().allMatch(line -> line.matches(
                "\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2} (INFO|ERROR) .*")));
    }

    @Test
    void logsFailureLocationMessageAndStackTraceAndMarksTableAndMigrationFailed() throws Exception {
        Path logPath = tempDir.resolve("migration.log");
        ByteArrayOutputStream consoleOut = new ByteArrayOutputStream();
        ByteArrayOutputStream consoleErr = new ByteArrayOutputStream();
        MigrationLogger logger = new MigrationLogger(logPath,
                Clock.fixed(Instant.parse("2026-12-22T01:00:00Z"), ZoneOffset.UTC),
                () -> 0L,
                new PrintStream(consoleOut, true, StandardCharsets.UTF_8),
                new PrintStream(consoleErr, true, StandardCharsets.UTF_8));
        IllegalArgumentException failure = createFailure();

        logger.logMigrationStart();
        logger.logTableStart("colors");
        logger.logError("colors", "CSV読み込み", failure);
        logger.logTableEnd("colors");
        logger.logMigrationEnd();

        String content = Files.readString(logPath);
        assertTrue(content.contains("2026-12-22 01:00:00 ERROR [colors] CSV読み込み失敗"));
        assertTrue(content.contains("MigrationLoggerTest"));
        assertTrue(content.contains("createFailure"));
        assertTrue(content.contains("エラー内容: sample failure"));
        assertTrue(content.contains("java.lang.IllegalArgumentException: sample failure"));
        assertTrue(content.contains("colors 移行結果: 失敗"));
        assertTrue(content.contains("移行結果: 失敗"));
        assertTrue(consoleErr.toString(StandardCharsets.UTF_8).contains("[colors] CSV読み込み失敗"));
    }

    @Test
    void rejectsNestedInitializationAndCloseMarksAnUnfinishedMigrationFailed() throws Exception {
        Path logPath = tempDir.resolve("migration.log");
        MigrationLogger logger = logger(logPath, new ByteArrayOutputStream(), new AtomicLong());

        logger.logMigrationStart();
        assertThrows(IllegalStateException.class, logger::logMigrationStart);
        logger.close();

        assertTrue(Files.readString(logPath).contains("移行結果: 失敗"));
        logger.logMigrationStart();
        logger.logMigrationEnd();
    }

    @Test
    void reportsLogFileInitializationFailureToConsole() throws Exception {
        Path fileInPlaceOfDirectory = tempDir.resolve("not-a-directory");
        Files.writeString(fileInPlaceOfDirectory, "occupied");
        ByteArrayOutputStream consoleErr = new ByteArrayOutputStream();
        PrintStream errorStream = new PrintStream(consoleErr, true, StandardCharsets.UTF_8);
        MigrationLogger logger = new MigrationLogger(fileInPlaceOfDirectory.resolve("migration.log"),
                Clock.fixed(Instant.parse("2026-12-22T01:00:00Z"), ZoneOffset.UTC),
                () -> 0L, errorStream, errorStream);

        assertThrows(IllegalStateException.class, logger::logMigrationStart);

        assertTrue(consoleErr.toString(StandardCharsets.UTF_8).contains(
                "2026-12-22 01:00:00 ERROR ログファイルを初期化できません"));
    }

    @Test
    void unfinishedTableIsRecordedAsFailedWhenMigrationEnds() throws Exception {
        Path logPath = tempDir.resolve("unfinished-table.log");
        MigrationLogger logger = logger(logPath, new ByteArrayOutputStream(), new AtomicLong());

        logger.logMigrationStart();
        logger.logTableStart("colors");
        logger.logMigrationEnd();

        String content = Files.readString(logPath);
        assertTrue(content.contains("[colors] 移行終了前にテーブル処理が終了していません"));
        assertTrue(content.contains("colors 移行結果: 失敗"));
        assertTrue(content.contains("移行結果: 失敗"));
    }

    @Test
    void rejectsNegativeCountsAndUnknownTables() throws Exception {
        Path logPath = tempDir.resolve("invalid-counts.log");
        MigrationLogger logger = logger(logPath, new ByteArrayOutputStream(), new AtomicLong());

        logger.logMigrationStart();
        logger.logTableStart("colors");
        assertThrows(IllegalArgumentException.class, () -> logger.logCsvReadCount("colors", -1));
        assertThrows(IllegalArgumentException.class, () -> logger.logTableStart("not_a_table"));
        assertThrows(IllegalArgumentException.class, () -> logger.logDb2InsertCount("missing_table", 0));
        // assertThrows(IllegalArgumentException.class, () ->
        // logger.logTableStart("batch_job_execution"));
        logger.logTableStart("batch_job_execution");
        logger.logTableEnd("batch_job_execution");
        logger.logTableEnd("colors");
        logger.logMigrationEnd();
    }

    @Test
    void recordsMultilineExceptionMessageAndCauseTraceWithoutLosingProjectLocation() throws Exception {
        Path logPath = tempDir.resolve("cause-error.log");
        MigrationLogger logger = logger(logPath, new ByteArrayOutputStream(), new AtomicLong());
        IllegalArgumentException cause = createFailure();
        RuntimeException wrapper = new RuntimeException("outer failure\nsecond line", cause);
        wrapper.setStackTrace(new StackTraceElement[] {
                new StackTraceElement("org.example.Wrapper", "wrap", "Wrapper.java", 12)
        });

        logger.logMigrationStart();
        logger.logTableStart("colors");
        logger.logError("colors", "CSV読み込み", wrapper);
        logger.logTableEnd("colors");
        logger.logMigrationEnd();

        String content = Files.readString(logPath);
        assertTrue(content.contains("エラー内容: outer failure\\nsecond line"));
        assertTrue(content.contains("Caused by: java.lang.IllegalArgumentException: sample failure"));
        assertTrue(content.contains("メソッド: createFailure"));
        assertTrue(content.contains("MigrationLoggerTest.createFailure"));
        assertFalse(content.contains("java.lang.RuntimeException: outer failure\nsecond line"));
    }

    @Test
    void explicitlyReportsWhenNoExceptionFrameCanBeLocated() throws Exception {
        Path logPath = tempDir.resolve("unknown-location.log");
        MigrationLogger logger = logger(logPath, new ByteArrayOutputStream(), new AtomicLong());
        IllegalStateException failure = new IllegalStateException("trace unavailable");
        failure.setStackTrace(new StackTraceElement[0]);

        logger.logMigrationStart();
        logger.logError("colors", "Db2登録", failure);
        logger.logMigrationEnd();

        String content = Files.readString(logPath);
        assertTrue(content.contains("発生箇所: 特定不可"));
        assertTrue(content.contains("メソッド: 特定不可"));
    }

    @Test
    void reportsFileWriteFailureToConsoleAndDoesNotFinishAsSuccessful() throws Exception {
        Path logPath = tempDir.resolve("write-failure.log");
        ByteArrayOutputStream consoleOut = new ByteArrayOutputStream();
        ByteArrayOutputStream consoleErr = new ByteArrayOutputStream();
        AtomicInteger flushes = new AtomicInteger();
        MigrationLogger.LogWriterFactory factory = (path, append) -> {
            BufferedWriter delegate = Files.newBufferedWriter(path, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    append ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);
            if (append) {
                return delegate;
            }
            return new BufferedWriter(delegate) {
                @Override
                public void flush() throws IOException {
                    if (flushes.incrementAndGet() == 2) {
                        throw new IOException("synthetic write failure");
                    }
                    super.flush();
                }
            };
        };
        MigrationLogger logger = new MigrationLogger(logPath,
                Clock.fixed(Instant.parse("2026-12-22T01:00:00Z"), ZoneOffset.UTC),
                () -> 0L,
                new PrintStream(consoleOut, true, StandardCharsets.UTF_8),
                new PrintStream(consoleErr, true, StandardCharsets.UTF_8),
                factory);

        logger.logMigrationStart();
        logger.logTableStart("colors");
        logger.logMigrationEnd();

        assertTrue(consoleErr.toString(StandardCharsets.UTF_8).contains("ログファイル書き込み失敗"));
        assertTrue(consoleOut.toString(StandardCharsets.UTF_8).contains("移行結果: 失敗"));
        assertTrue(Files.readString(logPath).contains("移行結果: 失敗"));
        assertFalse(Files.readString(logPath).contains("移行結果: 成功"));
    }

    @Test
    void closeFailureChangesFinalResultToFailure() throws Exception {
        Path logPath = tempDir.resolve("close-failure.log");
        ByteArrayOutputStream consoleOut = new ByteArrayOutputStream();
        ByteArrayOutputStream consoleErr = new ByteArrayOutputStream();
        MigrationLogger.LogWriterFactory factory = (path, append) -> {
            BufferedWriter delegate = Files.newBufferedWriter(path, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    append ? StandardOpenOption.APPEND : StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);
            if (append) {
                return delegate;
            }
            return new BufferedWriter(delegate) {
                @Override
                public void close() throws IOException {
                    super.close();
                    throw new IOException("synthetic close failure");
                }
            };
        };
        MigrationLogger logger = new MigrationLogger(logPath,
                Clock.fixed(Instant.parse("2026-12-22T01:00:00Z"), ZoneOffset.UTC),
                () -> 0L,
                new PrintStream(consoleOut, true, StandardCharsets.UTF_8),
                new PrintStream(consoleErr, true, StandardCharsets.UTF_8),
                factory);

        logger.logMigrationStart();
        logger.logMigrationEnd();

        assertTrue(consoleErr.toString(StandardCharsets.UTF_8).contains("ログファイル終了失敗"));
        assertTrue(consoleOut.toString(StandardCharsets.UTF_8).contains("移行結果: 失敗"));
        assertTrue(Files.readString(logPath).contains("移行結果: 失敗"));
        assertFalse(Files.readString(logPath).contains("移行結果: 成功"));
    }

    @Test
    void recordsPhaseStartAndEndWithAndWithoutDetail() throws Exception {
        Path logPath = tempDir.resolve("phase.log");
        ByteArrayOutputStream console = new ByteArrayOutputStream();
        MigrationLogger logger = logger(logPath, console, new AtomicLong());

        logger.logMigrationStart();
        logger.logTableStart("colors");
        logger.logPhaseStart("colors", "CSV読込");
        logger.logPhaseEnd("colors", "CSV読込", "件数=10");
        logger.logPhaseStart("colors", "移行後検証");
        logger.logPhaseEnd("colors", "移行後検証", null);
        logger.logTableEnd("colors");
        logger.logMigrationEnd();

        String content = Files.readString(logPath);
        assertTrue(content.contains("[colors] CSV読込開始"));
        assertTrue(content.contains("[colors] CSV読込完了 (件数=10)"));
        assertTrue(content.contains("[colors] 移行後検証開始"));
        assertTrue(content.contains("[colors] 移行後検証完了"));
        assertFalse(content.contains("[colors] 移行後検証完了 ("));
        assertEquals(console.toString(StandardCharsets.UTF_8), content);
    }

    @Test
    void rejectsPhaseLoggingWhenInactiveOrBlank() throws Exception {
        Path logPath = tempDir.resolve("phase-invalid.log");
        MigrationLogger logger = logger(logPath, new ByteArrayOutputStream(), new AtomicLong());

        assertThrows(IllegalStateException.class, () -> logger.logPhaseStart("colors", "CSV読込"));

        logger.logMigrationStart();
        logger.logTableStart("colors");
        assertThrows(IllegalArgumentException.class, () -> logger.logPhaseStart("colors", " "));
        assertThrows(IllegalArgumentException.class, () -> logger.logPhaseEnd("colors", "", "detail"));
        logger.logTableEnd("colors");
        logger.logMigrationEnd();
    }

    private MigrationLogger logger(Path logPath, ByteArrayOutputStream console, AtomicLong nanos) {
        PrintStream stream = new PrintStream(console, true, StandardCharsets.UTF_8);
        return new MigrationLogger(logPath,
                Clock.fixed(Instant.parse("2026-12-22T01:00:00Z"), ZoneOffset.UTC),
                nanos::get, stream, stream);
    }

    private IllegalArgumentException createFailure() {
        return new IllegalArgumentException("sample failure");
    }
}
