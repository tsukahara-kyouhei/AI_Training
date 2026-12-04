package jp.co.skig.officeorder.mapper;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/**
 * DB2 実機向けの MyBatis Mapper 統合テストに付与する共通アノテーション。
 *
 * <p>
 * 通常の {@code mvn test} では自動スキップされ、DB2 環境準備後に
 * {@code mvn test -Ddb2.test.enabled=true} で実行する。
 * 各テストメソッドは {@link Transactional} により終了時に自動ロールバックされる。
 * </p>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Tag("db2-mapper")
@EnabledIfSystemProperty(named = "db2.test.enabled", matches = "true")
@SpringBootTest
@Transactional
public @interface Db2MapperTest {
}