// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.orm.jpa.EntityManagerFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.repository.config.BootstrapMode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.support.TransactionTemplate;
import com.sconnect.server.dao.sql.citus.CitusConnectionInitSqlPostProcessor;
import com.sconnect.server.dao.sql.audit.AuditLogRepository;
import com.sconnect.server.dao.sql.event.EventRepository;
import com.sconnect.server.dao.util.ScAutoConfiguration;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Configuration
@ScAutoConfiguration
@ComponentScan({"com.sconnect.server.dao.sql", "com.sconnect.server.dao.attributes", "com.sconnect.server.dao.sqlts.dictionary", "com.sconnect.server.dao.cache", "com.sconnect.server.cache"})
@EnableJpaRepositories(value = {"com.sconnect.server.dao.sql", "com.sconnect.server.dao.sqlts.dictionary"},
        excludeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {EventRepository.class, AuditLogRepository.class}),
        bootstrapMode = BootstrapMode.LAZY)
public class JpaDaoConfig {

    @Bean
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties dataSourceProperties() {
        return new DataSourceProperties();
    }

    @Primary
    @ConfigurationProperties(prefix = "spring.datasource.hikari")
    @Bean
    public DataSource dataSource(@Qualifier("dataSourceProperties") DataSourceProperties dataSourceProperties) {
        // The Citus connection-init-sql is applied by citusConnectionInitSqlPostProcessor, not here: Spring binds
        // the spring.datasource.hikari.* properties only AFTER this factory method returns, so any connectionInitSql
        // set here would be overwritten by an operator-configured spring.datasource.hikari.connection-init-sql.
        return dataSourceProperties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    // Static so that registering the post-processor does not force early instantiation of this configuration class.
    // See CitusConnectionInitSqlPostProcessor for why the Citus session GUCs must be applied via a post-processor.
    @Bean
    public static CitusConnectionInitSqlPostProcessor citusConnectionInitSqlPostProcessor(Environment environment) {
        return new CitusConnectionInitSqlPostProcessor(environment, "dataSource");
    }

    @Primary
    @Bean
    public LocalContainerEntityManagerFactoryBean entityManagerFactory(@Qualifier("dataSource") DataSource dataSource,
                                                                       EntityManagerFactoryBuilder builder,
                                                                       @Autowired(required = false) SqlTsLatestDaoConfig tsLatestDaoConfig,
                                                                       @Autowired(required = false) SqlTsDaoConfig tsDaoConfig,
                                                                       @Autowired(required = false) TimescaleDaoConfig timescaleDaoConfig,
                                                                       @Autowired(required = false) TimescaleTsLatestDaoConfig timescaleTsLatestDaoConfig) {
        List<String> packages = new ArrayList<>();
        packages.add("com.sconnect.server.dao.model.sql");
        packages.add("com.sconnect.server.dao.model.sqlts.dictionary");
        if (tsLatestDaoConfig != null) {
            packages.add("com.sconnect.server.dao.model.sqlts.latest");
        }
        if (tsDaoConfig != null) {
            packages.add("com.sconnect.server.dao.model.sqlts.ts");
        }
        if (timescaleDaoConfig != null) {
            packages.add("com.sconnect.server.dao.model.sqlts.timescale");
        }
        if (timescaleTsLatestDaoConfig != null) {
            packages.add("com.sconnect.server.dao.model.sqlts.latest");
        }
        return builder
                .dataSource(dataSource)
                .packages(packages.toArray(String[]::new))
                .persistenceUnit("default")
                .build();
    }

    @Primary
    @Bean
    public JpaTransactionManager transactionManager(@Qualifier("entityManagerFactory") LocalContainerEntityManagerFactoryBean entityManagerFactory) {
        return new JpaTransactionManager(Objects.requireNonNull(entityManagerFactory.getObject()));
    }

    @Primary
    @Bean
    public TransactionTemplate transactionTemplate(@Qualifier("transactionManager") JpaTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }

    @Primary
    @Bean
    public JdbcTemplate jdbcTemplate(@Qualifier("dataSource") DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Primary
    @Bean
    public NamedParameterJdbcTemplate namedParameterJdbcTemplate(@Qualifier("dataSource") DataSource dataSource) {
        return new NamedParameterJdbcTemplate(dataSource);
    }

}
