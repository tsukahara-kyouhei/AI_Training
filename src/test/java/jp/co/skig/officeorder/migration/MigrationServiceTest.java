package jp.co.skig.officeorder.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;

import javax.sql.DataSource;

import jp.co.skig.officeorder.migration.csv.MigrationCsvReader;
import jp.co.skig.officeorder.migration.jdbc.Db2BatchWriter;
import jp.co.skig.officeorder.migration.logging.MigrationLogger;
import jp.co.skig.officeorder.migration.verify.MigrationVerificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

import java.sql.Connection;

class MigrationServiceTest {

        @TempDir
        Path tempDir;

        @Test
        void rejectsMissingCsvAndStopsBeforeRegistration() throws IOException {
                MigrationCsvReader reader = mock(MigrationCsvReader.class);
                Db2BatchWriter writer = mock(Db2BatchWriter.class);
                MigrationLogger logger = mock(MigrationLogger.class);
                MigrationVerificationService verification = mock(MigrationVerificationService.class);
                DataSource dataSource = mock(DataSource.class);
                PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
                TransactionStatus status = mock(TransactionStatus.class);
                when(transactionManager.getTransaction(any())).thenReturn(status);
                when(writer.tableRegistrationOrder()).thenReturn(List.of("colors"));
                when(writer.counts()).thenReturn(new Db2BatchWriter.InsertResult(0, 0, 0, 0, 0));

                MigrationService service = new MigrationService(
                                reader, writer, logger, verification, dataSource,
                                transactionManager, tempDir.resolve("csv").toString(),
                                tempDir.resolve("export").toString(), 200);

                MigrationService.MigrationException exception = assertThrows(
                                MigrationService.MigrationException.class, service::migrate);

                assertEquals("colors", exception.tableName());
                verify(logger).logMigrationStart();
                verify(writer).resetCounts();
                verify(logger).logTableStart("colors");
                // verify(logger).logPhaseStart("colors", "CSV読込");

                verify(reader, never()).openCursor(any(Path.class));
                verify(writer, never()).write(any(Chunk.class));
                verify(logger).logError(eq("colors"), eq("CSV読込"), any(Exception.class));
                verify(logger).logError(eq("colors"), eq("テーブル移行"), any(Exception.class));
                verify(logger).logTableEnd("colors", false);
                verify(logger).logMigrationEnd(false);
                verify(logger).close();
        }

        @Test
        void createsChunkForOneTableAndUsesSameTransactionTemplate() throws Exception {
                Path csvDir = tempDir.resolve("csv");
                Files.createDirectories(csvDir);
                Path exportDir = tempDir.resolve("export");
                Files.createDirectories(exportDir);
                Files.writeString(csvDir.resolve("colors.csv"),
                                "color_id,color_name,color_code,swatch_type,sort_order,is_active,created_at,updated_at\n"
                                                + "1,Red,#ff0000,solid,1,true,2026-12-23 00:00:00,2026-12-23 00:00:00\n");
                Files.writeString(exportDir.resolve("colors.sql"),
                                "SELECT ... ORDER BY \"color_id\";");

                MigrationCsvReader reader = mock(MigrationCsvReader.class);
                MigrationCsvReader.CsvCursor cursor = mock(MigrationCsvReader.CsvCursor.class);

                List<String> headers = List.of(
                                "color_id",
                                "color_name",
                                "color_code",
                                "swatch_type",
                                "sort_order",
                                "is_active",
                                "created_at",
                                "updated_at");

                when(cursor.headers()).thenReturn(headers);
                when(cursor.next()).thenReturn(
                                new MigrationCsvReader.CsvRow(1, List.of(
                                                "1", "Red", "#ff0000", "solid", "1", "true",
                                                "2026-12-23 00:00:00", "2026-12-23 00:00:00"),
                                                java.util.Collections.nCopies(8, false)),
                                (MigrationCsvReader.CsvRow) null);
                when(reader.openCursor(any(Path.class))).thenReturn(cursor);

                Db2BatchWriter writer = mock(Db2BatchWriter.class);
                when(writer.tableRegistrationOrder()).thenReturn(List.of("colors"));
                when(writer.counts()).thenReturn(new Db2BatchWriter.InsertResult(0, 0, 0, 0, 0));

                MigrationLogger logger = mock(MigrationLogger.class);
                MigrationVerificationService verification = mock(MigrationVerificationService.class);
                when(verification.selectRowsSql(eq("colors"), any())).thenReturn(
                                "SELECT ... FROM COLORS ORDER BY COLOR_ID");
                MigrationVerificationService.CountResult count = new MigrationVerificationService.CountResult("colors",
                                1, 1, 0);
                MigrationVerificationService.RowComparison rows = new MigrationVerificationService.RowComparison(
                                "colors", 1, 0, List.of());
                when(verification.verify(eq("colors"), any(Path.class), any(), any()))
                                .thenReturn(new MigrationVerificationService.VerificationReport(count, rows));

                DataSource dataSource = mock(DataSource.class);
                Connection connection = mock(Connection.class);
                PreparedStatement statement = mock(PreparedStatement.class);
                ResultSet resultSet = mock(ResultSet.class);
                when(dataSource.getConnection()).thenReturn(connection);
                when(connection.prepareStatement(any(String.class))).thenReturn(statement);
                when(statement.executeQuery()).thenReturn(resultSet);

                PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
                TransactionStatus status = mock(TransactionStatus.class);
                when(transactionManager.getTransaction(any())).thenReturn(status);

                MigrationService service = new MigrationService(
                                reader, writer, logger, verification, dataSource,
                                transactionManager, csvDir.toString(), exportDir.toString(), 200);

                MigrationService.MigrationResult result = service.migrate();

                assertTrue(result.success());
                assertEquals(1, result.targetTableCount());
                assertEquals(1, result.verificationSuccessCount());
                assertEquals(0, result.verificationFailureCount());

                verify(writer).resetCounts();
                verify(writer).write(any(Chunk.class));

                verify(reader).openCursor(csvDir.resolve("colors.csv"));

                verify(verification).selectRowsSql(eq("colors"), any());
                verify(verification).verify(eq("colors"), eq(csvDir.resolve("colors.csv")), eq(connection),
                                eq(resultSet));
                // verify(writer).write(any(Chunk.class));
                verify(logger).logMigrationStart();
                verify(logger).logTableStart("colors");
                verify(logger).logPhaseEnd("colors", "CSV読込", "件数=1");
                verify(logger).logPhaseStart("colors", "Db2登録");
                verify(logger).logCsvReadCount("colors", 1);
                verify(logger).logDb2InsertCount("colors", 0);
                verify(logger).logPhaseEnd("colors", "Db2登録", "成功件数=0");
                verify(logger).logPhaseStart("colors", "移行後検証");
                verify(logger).logPhaseEnd("colors", "移行後検証", "一致");
                verify(logger).logTableEnd("colors", true);
                verify(logger).logMigrationEnd(true);
                verify(logger).close();
        }

        @Test
        void logsDb2PhaseFailureWhenBatchWriteThrows() throws Exception {
                Path csvDir = tempDir.resolve("csv");
                Files.createDirectories(csvDir);
                Path exportDir = tempDir.resolve("export");
                Files.createDirectories(exportDir);
                Files.writeString(csvDir.resolve("colors.csv"),
                                "color_id,color_name,color_code,swatch_type,sort_order,is_active,created_at,updated_at\n"
                                                + "1,Red,#ff0000,solid,1,true,2026-12-23 00:00:00,2026-12-23 00:00:00\n");
                Files.writeString(exportDir.resolve("colors.sql"),
                                "SELECT ... ORDER BY \"color_id\";");

                MigrationCsvReader reader = mock(MigrationCsvReader.class);
                MigrationCsvReader.CsvCursor cursor = mock(MigrationCsvReader.CsvCursor.class);
                List<String> headers = List.of(
                                "color_id", "color_name", "color_code", "swatch_type",
                                "sort_order", "is_active", "created_at", "updated_at");

                when(cursor.headers()).thenReturn(headers);
                when(cursor.next()).thenReturn(
                                new MigrationCsvReader.CsvRow(1, List.of(
                                                "1", "Red", "#ff0000", "solid", "1", "true",
                                                "2026-12-23 00:00:00", "2026-12-23 00:00:00"),
                                                java.util.Collections.nCopies(8, false)),
                                (MigrationCsvReader.CsvRow) null);
                when(reader.openCursor(any(Path.class))).thenReturn(cursor);

                Db2BatchWriter writer = mock(Db2BatchWriter.class);
                when(writer.tableRegistrationOrder()).thenReturn(List.of("colors"));
                when(writer.counts()).thenReturn(new Db2BatchWriter.InsertResult(0, 0, 0, 0, 0));
                org.mockito.Mockito.doThrow(new RuntimeException("synthetic db2 error"))
                                .when(writer).write(any(Chunk.class));

                MigrationLogger logger = mock(MigrationLogger.class);
                MigrationVerificationService verification = mock(MigrationVerificationService.class);
                DataSource dataSource = mock(DataSource.class);

                PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
                TransactionStatus status = mock(TransactionStatus.class);
                when(transactionManager.getTransaction(any())).thenReturn(status);

                MigrationService service = new MigrationService(
                                reader, writer, logger, verification, dataSource,
                                transactionManager, csvDir.toString(), exportDir.toString(), 200);

                MigrationService.MigrationException exception = assertThrows(
                                MigrationService.MigrationException.class, service::migrate);

                assertEquals("colors", exception.tableName());
                verify(logger).logMigrationStart();
                verify(logger).logTableStart("colors");
                verify(logger).logPhaseStart("colors", "CSV読込");
                verify(logger).logPhaseEnd("colors", "CSV読込", "件数=1");
                verify(logger).logPhaseStart("colors", "Db2登録");
                verify(logger).logError(eq("colors"), eq("Db2登録"), any(Exception.class));
                verify(logger).logError(eq("colors"), eq("テーブル移行"), any(Exception.class));
                verify(logger, never()).logPhaseStart("colors", "移行後検証");
                verify(verification, never()).verify(any(), any(), any(), any());
                verify(logger).logTableEnd("colors", false);
                verify(logger).logMigrationEnd(false);
                verify(logger).close();
        }

        @Test
        void logsVerificationPhaseFailureWhenRowsDoNotMatch() throws Exception {
                Path csvDir = tempDir.resolve("csv");
                Files.createDirectories(csvDir);
                Path exportDir = tempDir.resolve("export");
                Files.createDirectories(exportDir);
                Files.writeString(csvDir.resolve("colors.csv"),
                                "color_id,color_name,color_code,swatch_type,sort_order,is_active,created_at,updated_at\n"
                                                + "1,Red,#ff0000,solid,1,true,2026-12-23 00:00:00,2026-12-23 00:00:00\n");
                Files.writeString(exportDir.resolve("colors.sql"),
                                "SELECT ... ORDER BY \"color_id\";");

                MigrationCsvReader reader = mock(MigrationCsvReader.class);
                MigrationCsvReader.CsvCursor cursor = mock(MigrationCsvReader.CsvCursor.class);
                List<String> headers = List.of(
                                "color_id", "color_name", "color_code", "swatch_type",
                                "sort_order", "is_active", "created_at", "updated_at");

                when(cursor.headers()).thenReturn(headers);
                when(cursor.next()).thenReturn(
                                new MigrationCsvReader.CsvRow(1, List.of(
                                                "1", "Red", "#ff0000", "solid", "1", "true",
                                                "2026-12-23 00:00:00", "2026-12-23 00:00:00"),
                                                java.util.Collections.nCopies(8, false)),
                                (MigrationCsvReader.CsvRow) null);
                when(reader.openCursor(any(Path.class))).thenReturn(cursor);

                Db2BatchWriter writer = mock(Db2BatchWriter.class);
                when(writer.tableRegistrationOrder()).thenReturn(List.of("colors"));
                when(writer.counts()).thenReturn(new Db2BatchWriter.InsertResult(0, 0, 0, 0, 0));

                MigrationLogger logger = mock(MigrationLogger.class);
                MigrationVerificationService verification = mock(MigrationVerificationService.class);
                when(verification.selectRowsSql(eq("colors"), any())).thenReturn(
                                "SELECT ... FROM COLORS ORDER BY COLOR_ID");
                MigrationVerificationService.CountResult count = new MigrationVerificationService.CountResult(
                                "colors", 1, 1, 0);
                MigrationVerificationService.Mismatch mismatch = mock(
                                MigrationVerificationService.Mismatch.class);
                MigrationVerificationService.RowComparison rows = new MigrationVerificationService.RowComparison(
                                "colors", 1, 1, List.of(mismatch));
                when(verification.verify(eq("colors"), any(Path.class), any(), any()))
                                .thenReturn(new MigrationVerificationService.VerificationReport(count, rows));

                DataSource dataSource = mock(DataSource.class);
                Connection connection = mock(Connection.class);
                PreparedStatement statement = mock(PreparedStatement.class);
                ResultSet resultSet = mock(ResultSet.class);
                when(dataSource.getConnection()).thenReturn(connection);
                when(connection.prepareStatement(any(String.class))).thenReturn(statement);
                when(statement.executeQuery()).thenReturn(resultSet);

                PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);
                TransactionStatus status = mock(TransactionStatus.class);
                when(transactionManager.getTransaction(any())).thenReturn(status);

                MigrationService service = new MigrationService(
                                reader, writer, logger, verification, dataSource,
                                transactionManager, csvDir.toString(), exportDir.toString(), 200);

                MigrationService.MigrationException exception = assertThrows(
                                MigrationService.MigrationException.class, service::migrate);

                assertEquals("colors", exception.tableName());
                verify(logger).logMigrationStart();
                verify(logger).logTableStart("colors");
                verify(logger).logPhaseStart("colors", "CSV読込");
                verify(logger).logPhaseEnd("colors", "CSV読込", "件数=1");
                verify(logger).logPhaseStart("colors", "Db2登録");
                verify(logger).logDb2InsertCount("colors", 0);
                verify(logger).logPhaseEnd("colors", "Db2登録", "成功件数=0");
                verify(logger).logPhaseStart("colors", "移行後検証");
                verify(logger).logError(eq("colors"), eq("移行後検証"), any(Exception.class));
                verify(logger).logError(eq("colors"), eq("テーブル移行"), any(Exception.class));
                verify(logger, never()).logPhaseEnd(eq("colors"), eq("移行後検証"), any());
                verify(logger).logTableEnd("colors", false);
                verify(logger).logMigrationEnd(false);
                verify(logger).close();
        }
}
