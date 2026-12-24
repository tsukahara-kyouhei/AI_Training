package jp.co.skig.officeorder.migration.logging;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

import jp.co.skig.officeorder.migration.transform.CsvDb2TableColumns;
import org.springframework.stereotype.Component;

/**
 * Writes migration lifecycle and error messages to the console and migration
 * log file.
 *
 * <p>
 * The log file is initialized only when {@link #logMigrationStart()} is called.
 * This class records status and does not perform CSV or database operations.
 * </p>
 */
@Component
public class MigrationLogger implements AutoCloseable {

    private static final Path DEFAULT_LOG_PATH = Path.of("logs", "migration.log");
    private static final String PROJECT_PACKAGE_PREFIX = "jp.co.skig.officeorder.";
    private static final Set<String> MIGRATION_TABLES = migrationTableNames();
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path logPath;
    private final Clock clock;
    private final LongSupplier nanoTime;
    private final PrintStream consoleOut;
    private final PrintStream consoleErr;
    private final LogWriterFactory logWriterFactory;
    private final Map<String, TableRun> tableRuns = new LinkedHashMap<>();

    private BufferedWriter fileWriter;
    private long migrationStartNanos;
    private boolean migrationStarted;
    private boolean migrationFailed;

    public MigrationLogger() {
        this(DEFAULT_LOG_PATH, Clock.systemDefaultZone(), System::nanoTime, System.out, System.err);
    }

    MigrationLogger(Path logPath, Clock clock, LongSupplier nanoTime,
            PrintStream consoleOut, PrintStream consoleErr) {
        this(logPath, clock, nanoTime, consoleOut, consoleErr, MigrationLogger::openLogWriter);
    }

    MigrationLogger(Path logPath, Clock clock, LongSupplier nanoTime,
            PrintStream consoleOut, PrintStream consoleErr, LogWriterFactory logWriterFactory) {
        this.logPath = Objects.requireNonNull(logPath, "logPath");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.nanoTime = Objects.requireNonNull(nanoTime, "nanoTime");
        this.consoleOut = Objects.requireNonNull(consoleOut, "consoleOut");
        this.consoleErr = Objects.requireNonNull(consoleErr, "consoleErr");
        this.logWriterFactory = Objects.requireNonNull(logWriterFactory, "logWriterFactory");
    }

    /** Creates or truncates the log file and starts a new migration log session. */
    public synchronized void logMigrationStart() {
        if (migrationStarted) {
            throw new IllegalStateException("A migration logging session is already active");
        }
        try {
            fileWriter = logWriterFactory.open(logPath, false);
        } catch (IOException ex) {
            migrationFailed = true;
            writeConsole("ERROR", timestamp() + " ERROR ログファイルを初期化できません: "
                    + ex.getClass().getSimpleName());
            throw new IllegalStateException("Unable to initialize migration log file", ex);
        }

        migrationStarted = true;
        migrationFailed = false;
        tableRuns.clear();
        migrationStartNanos = nanoTime.getAsLong();
        writeLine("INFO", "データ移行開始");
        if (fileWriter == null) {
            throw new IllegalStateException("Unable to write the migration start record");
        }
    }

    /**
     * Records the migration end, elapsed seconds, final result, then closes the log
     * file.
     */
    public synchronized void logMigrationEnd() {
        logMigrationEnd(!migrationFailed);
    }

    /** Records the migration end with an explicit overall result. */
    public synchronized void logMigrationEnd(boolean successful) {
        requireActiveMigration();
        if (!successful) {
            migrationFailed = true;
        }
        for (Map.Entry<String, TableRun> entry : tableRuns.entrySet()) {
            TableRun run = entry.getValue();
            if (!run.ended) {
                run.failed = true;
                run.ended = true;
                writeLine("ERROR", "[" + entry.getKey() + "] 移行終了前にテーブル処理が終了していません");
                writeLine("INFO", entry.getKey() + " 移行終了");
                writeLine("INFO", entry.getKey() + " 処理時間: "
                        + elapsedSeconds(run.startNanos, nanoTime.getAsLong()) + "秒");
                writeLine("INFO", entry.getKey() + " 移行結果: 失敗");
                migrationFailed = true;
            }
        }

        writeLine("INFO", "データ移行終了");
        writeLine("INFO", "全体処理時間: "
                + elapsedSeconds(migrationStartNanos, nanoTime.getAsLong()) + "秒");
        closeFileWriter();
        writeFinalResult();
        migrationStarted = false;
    }

    public synchronized void logTableStart(String tableName) {
        requireActiveMigration();
        String table = normalizeTable(tableName);
        TableRun current = tableRuns.get(table);
        if (current != null && !current.ended) {
            throw new IllegalStateException("Table logging session is already active: " + table);
        }
        tableRuns.put(table, new TableRun(nanoTime.getAsLong()));
        writeLine("INFO", table + " 移行開始");
    }

    public synchronized void logCsvReadCount(String tableName, long count) {
        logTableCount(tableName, count, "CSV読込件数");
    }

    public synchronized void logDb2InsertCount(String tableName, long count) {
        logTableCount(tableName, count, "Db2登録件数");
    }

    public synchronized void logTableEnd(String tableName) {
        logTableEnd(tableName, true);
    }

    public synchronized void logTableEnd(String tableName, boolean successful) {
        requireActiveMigration();
        String table = normalizeTable(tableName);
        TableRun run = requireActiveTable(table);
        if (!successful) {
            run.failed = true;
            migrationFailed = true;
        }
        run.ended = true;
        writeLine("INFO", table + " 移行終了");
        writeLine("INFO", table + " 処理時間: "
                + elapsedSeconds(run.startNanos, nanoTime.getAsLong()) + "秒");
        writeLine("INFO", table + " 移行結果: " + (run.failed ? "失敗" : "成功"));
    }

    public synchronized void logPhaseStart(String tableName, String phase) {
        requireActiveMigration();
        String table = normalizeTable(tableName);
        String action = safeText(requireText(phase, "phase"));
        writeLine("INFO", "[" + table + "] " + action + "開始");
    }

    public synchronized void logPhaseEnd(String tableName, String phase, String detail) {
        requireActiveMigration();
        String table = normalizeTable(tableName);
        String action = safeText(requireText(phase, "phase"));
        writeLine("INFO", "[" + table + "] " + action + "完了"
                + (detail == null || detail.isBlank() ? "" : " (" + safeText(detail) + ")"));
    }

    /**
     * Records a failure and its Java location and stack trace.
     *
     * <p>
     * Pass exceptions that do not contain CSV values, credentials, or other
     * sensitive
     * information in their message or stack trace.
     * </p>
     */
    public synchronized void logError(String tableName, String operation, Throwable error) {
        requireActiveMigration();
        String table = normalizeTable(tableName);
        String action = safeText(requireText(operation, "operation"));
        Objects.requireNonNull(error, "error");

        migrationFailed = true;
        TableRun run = tableRuns.get(table);
        if (run != null) {
            run.failed = true;
        }
        writeLine("ERROR", "[" + table + "] " + action + "失敗");

        StackTraceElement location = firstApplicationFrame(error);
        if (location != null) {
            writeLine("ERROR", "発生箇所: " + location.getClassName() + ":" + location.getLineNumber());
            writeLine("ERROR", "メソッド: " + location.getMethodName());
        } else {
            writeLine("ERROR", "発生箇所: 特定不可");
            writeLine("ERROR", "メソッド: 特定不可");
        }
        String message = error.getMessage();
        writeLine("ERROR", "エラー内容: " + (message == null || message.isBlank()
                ? error.getClass().getName()
                : safeText(message)));
        writeStackTrace(error);
        if (run == null || run.ended) {
            writeLine("INFO", table + " 移行結果: 失敗");
        }
    }

    @Override
    public synchronized void close() {
        if (migrationStarted) {
            logMigrationEnd(false);
        } else {
            closeFileWriter();
        }
    }

    private void logTableCount(String tableName, long count, String label) {
        requireActiveMigration();
        if (count < 0) {
            throw new IllegalArgumentException("Count must not be negative");
        }
        String table = normalizeTable(tableName);
        requireActiveTable(table);
        writeLine("INFO", table + " " + label + ": " + count);
    }

    private TableRun requireActiveTable(String table) {
        TableRun run = tableRuns.get(table);
        if (run == null || run.ended) {
            throw new IllegalStateException("Table logging session is not active: " + table);
        }
        return run;
    }

    private void requireActiveMigration() {
        if (!migrationStarted) {
            throw new IllegalStateException("Migration logging session has not been started");
        }
    }

    private String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private void writeStackTrace(Throwable error) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        writeThrowable(error, "", visited);
    }

    private StackTraceElement firstApplicationFrame(Throwable error) {
        List<Throwable> throwables = throwableGraph(error);
        for (Throwable throwable : throwables) {
            for (StackTraceElement frame : throwable.getStackTrace()) {
                if (frame.getClassName().startsWith(PROJECT_PACKAGE_PREFIX)
                        && !frame.getClassName().equals(MigrationLogger.class.getName())) {
                    return frame;
                }
            }
        }
        for (Throwable throwable : throwables) {
            for (StackTraceElement frame : throwable.getStackTrace()) {
                if (!frame.getClassName().equals(MigrationLogger.class.getName())) {
                    return frame;
                }
            }
        }
        return null;
    }

    private List<Throwable> throwableGraph(Throwable error) {
        List<Throwable> result = new ArrayList<>();
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        ArrayDeque<Throwable> pending = new ArrayDeque<>();
        pending.add(error);
        while (!pending.isEmpty()) {
            Throwable current = pending.removeFirst();
            if (!visited.add(current)) {
                continue;
            }
            result.add(current);
            if (current.getCause() != null) {
                pending.addLast(current.getCause());
            }
            for (Throwable suppressed : current.getSuppressed()) {
                pending.addLast(suppressed);
            }
        }
        return List.copyOf(result);
    }

    private void writeThrowable(Throwable error, String prefix, Set<Throwable> visited) {
        if (!visited.add(error)) {
            writeLine("ERROR", prefix + "[circular throwable reference: "
                    + error.getClass().getName() + "]");
            return;
        }
        writeLine("ERROR", prefix + error);
        for (StackTraceElement frame : error.getStackTrace()) {
            writeLine("ERROR", "\tat " + frame);
        }
        for (Throwable suppressed : error.getSuppressed()) {
            writeThrowable(suppressed, "Suppressed: ", visited);
        }
        Throwable cause = error.getCause();
        if (cause != null) {
            writeThrowable(cause, "Caused by: ", visited);
        }
    }

    private String normalizeTable(String tableName) {
        String table = requireText(tableName, "tableName").toLowerCase(Locale.ROOT);
        if (!MIGRATION_TABLES.contains(table)) {
            throw new IllegalArgumentException("Unknown migration table");
        }
        return table;
    }

    /*
     * private static Set<String> businessTableNames() {
     * Set<String> tables = new HashSet<>(CsvDb2TableColumns.tableNames());
     * tables.removeIf(table -> table.startsWith("batch_"));
     * if (tables.size() != 28) {
     * throw new IllegalStateException("Expected 28 business migration tables");
     * }
     * return Set.copyOf(tables);
     * }
     */

    private static Set<String> migrationTableNames() {
        Set<String> tables = new HashSet<>(CsvDb2TableColumns.tableNames());

        if (tables.size() != 34) {
            throw new IllegalStateException(
                    "Expected 34 migration tables");
        }

        return Set.copyOf(tables);
    }

    private long elapsedSeconds(long startNanos, long endNanos) {
        return TimeUnit.NANOSECONDS.toSeconds(Math.max(0L, endNanos - startNanos));
    }

    private String timestamp() {
        return LocalDateTime.now(clock).format(TIMESTAMP);
    }

    private synchronized void writeLine(String level, String message) {
        String levelPadding = "INFO".equals(level) ? "  " : " ";
        String line = timestamp() + " " + level + levelPadding + safeText(message);
        writeConsole(level, line);
        if (fileWriter == null) {
            return;
        }
        try {
            fileWriter.write(line);
            fileWriter.newLine();
            fileWriter.flush();
        } catch (IOException ex) {
            migrationFailed = true;
            writeConsole("ERROR", timestamp() + " ERROR ログファイル書き込み失敗: "
                    + ex.getClass().getSimpleName());
            closeFileWriter();
        }
    }

    private void writeFinalResult() {
        String outcome = migrationFailed ? "失敗" : "成功";
        boolean resultWritten = appendFinalResult(outcome);
        if (!resultWritten) {
            migrationFailed = true;
            outcome = "失敗";
            appendFinalResult(outcome);
        }
        writeConsole("INFO", formatLine("INFO", "移行結果: " + outcome));
    }

    private boolean appendFinalResult(String outcome) {
        BufferedWriter finalWriter = null;
        try {
            finalWriter = logWriterFactory.open(logPath, true);
            finalWriter.write(formatLine("INFO", "移行結果: " + outcome));
            finalWriter.newLine();
            finalWriter.flush();
            finalWriter.close();
            return true;
        } catch (IOException ex) {
            migrationFailed = true;
            writeConsole("ERROR", formatLine("ERROR", "ログファイル終了失敗: "
                    + ex.getClass().getSimpleName()));
            if (finalWriter != null) {
                try {
                    finalWriter.close();
                } catch (IOException closeException) {
                    writeConsole("ERROR", formatLine("ERROR", "ログファイル終了失敗: "
                            + closeException.getClass().getSimpleName()));
                }
            }
            return false;
        }
    }

    private String formatLine(String level, String message) {
        String levelPadding = "INFO".equals(level) ? "  " : " ";
        return timestamp() + " " + level + levelPadding + safeText(message);
    }

    private void writeConsole(String level, String line) {
        PrintStream stream = "ERROR".equals(level) ? consoleErr : consoleOut;
        stream.println(safeText(line));
    }

    private String safeText(String value) {
        StringBuilder safe = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character == '\r') {
                safe.append("\\r");
            } else if (character == '\n') {
                safe.append("\\n");
            } else if (character == '\t') {
                safe.append("\\t");
            } else if (Character.isISOControl(character)) {
                safe.append('?');
            } else {
                safe.append(character);
            }
        }
        return safe.toString();
    }

    private void closeFileWriter() {
        if (fileWriter == null) {
            return;
        }
        try {
            fileWriter.close();
        } catch (IOException ex) {
            migrationFailed = true;
            writeConsole("ERROR", timestamp() + " ERROR ログファイル終了失敗: "
                    + ex.getClass().getSimpleName());
        } finally {
            fileWriter = null;
        }
    }

    private static BufferedWriter openLogWriter(Path path, boolean append) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        if (append) {
            return Files.newBufferedWriter(path, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE);
        }
        return Files.newBufferedWriter(path, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE);
    }

    @FunctionalInterface
    interface LogWriterFactory {
        BufferedWriter open(Path path, boolean append) throws IOException;
    }

    private static final class TableRun {
        private final long startNanos;
        private boolean failed;
        private boolean ended;

        private TableRun(long startNanos) {
            this.startNanos = startNanos;
        }
    }
}
