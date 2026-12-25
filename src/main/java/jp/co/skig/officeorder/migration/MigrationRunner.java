package jp.co.skig.officeorder.migration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Explicit, opt-in entry point for the one-time Db2 CSV migration. */
@Component
@ConditionalOnProperty(name = "migration.run.enabled", havingValue = "true")
public final class MigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MigrationRunner.class);

    private final MigrationService migrationService;

    public MigrationRunner(MigrationService migrationService) {
        this.migrationService = migrationService;
    }

    @Override
    public void run(ApplicationArguments args) {
        final MigrationService.MigrationResult result;
        try {
            result = migrationService.migrate();
        } catch (MigrationService.MigrationException ex) {
            log.error("Explicit Db2 migration failed: table={}, operation={}",
                    ex.tableName(), ex.operationMessage());
            throw ex;
        }

        log.info("Explicit Db2 migration summary: targetTables={}, csvRows={}, conversionSuccess={}, "
                        + "conversionFailure={}, db2Committed={}, db2Failed={}, verificationSuccess={}, "
                        + "verificationFailure={}, success={}",
                result.targetTableCount(),
                result.csvReadCount(),
                result.conversionSuccessCount(),
                result.conversionFailureCount(),
                result.db2SuccessCount(),
                result.db2FailureCount(),
                result.verificationSuccessCount(),
                result.verificationFailureCount(),
                result.success());

        if (!result.success()) {
            throw new IllegalStateException("Db2 migration completed with verification failures");
        }
    }
}