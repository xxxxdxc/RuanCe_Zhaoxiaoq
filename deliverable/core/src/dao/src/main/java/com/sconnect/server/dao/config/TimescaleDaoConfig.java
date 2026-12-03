// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.config;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.repository.config.BootstrapMode;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import com.sconnect.server.dao.util.ScAutoConfiguration;
import com.sconnect.server.dao.util.TimescaleDBTsDao;

@Configuration
@ScAutoConfiguration
@ComponentScan({"com.sconnect.server.dao.sqlts.timescale"})
@EnableJpaRepositories(value = {"com.sconnect.server.dao.sqlts.timescale", "com.sconnect.server.dao.sqlts.insert.timescale"}, bootstrapMode = BootstrapMode.LAZY)
@EnableTransactionManagement
@TimescaleDBTsDao
public class TimescaleDaoConfig {

}
