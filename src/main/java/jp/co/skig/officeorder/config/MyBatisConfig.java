package jp.co.skig.officeorder.config;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import jp.co.skig.officeorder.common.AppTimeProvider;
import jp.co.skig.officeorder.mapper.typehandler.UtcOffsetDateTimeTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.mybatis.spring.boot.autoconfigure.ConfigurationCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis の Db2 向け追加設定を行うコンフィグレーション。
 */
@Configuration
public class MyBatisConfig {

    private static final ZoneId DEFAULT_APP_ZONE = ZoneId.of("Asia/Tokyo");

    @Bean
    public ConfigurationCustomizer utcOffsetDateTimeTypeHandlerCustomizer(
            ObjectProvider<AppTimeProvider> appTimeProviderProvider) {
        ZoneId appZoneId = appTimeProviderProvider.stream()
                .map(AppTimeProvider::zoneId)
                .findFirst()
                .orElse(DEFAULT_APP_ZONE);

        return configuration -> {
            UtcOffsetDateTimeTypeHandler handler = new UtcOffsetDateTimeTypeHandler(appZoneId);
            configuration.getTypeHandlerRegistry().register(OffsetDateTime.class, handler);
            configuration.getTypeHandlerRegistry().register(OffsetDateTime.class, JdbcType.TIMESTAMP, handler);
        };
    }
}