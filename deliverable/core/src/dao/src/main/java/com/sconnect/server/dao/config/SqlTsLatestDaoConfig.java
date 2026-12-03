// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.config;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.repository.config.BootstrapMode;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import com.sconnect.server.dao.util.SqlTsLatestDao;
import com.sconnect.server.dao.util.ScAutoConfiguration;

@Configuration
@ScAutoConfiguration
@ComponentScan({"com.sconnect.server.dao.sqlts.sql"})
@EnableJpaRepositories(value = {"com.sconnect.server.dao.sqlts.insert.latest.sql", "com.sconnect.server.dao.sqlts.latest"}, bootstrapMode = BootstrapMode.LAZY)
@EnableTransactionManagement
@SqlTsLatestDao
public class SqlTsLatestDaoConfig {

}
