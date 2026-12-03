// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao;

import org.junit.runner.RunWith;
import org.mockito.Answers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.support.DirtiesContextTestExecutionListener;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.dao.config.DedicatedEventsJpaDaoConfig;
import com.sconnect.server.dao.config.DefaultDedicatedJpaDaoConfig;
import com.sconnect.server.dao.config.JpaDaoConfig;
import com.sconnect.server.dao.config.SqlTsDaoConfig;
import com.sconnect.server.dao.config.SqlTsLatestDaoConfig;
import com.sconnect.server.dao.service.DaoSqlTest;

/**
 * Created by Valerii Sosliuk on 4/22/2017.
 */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = {JpaDaoConfig.class, SqlTsDaoConfig.class, SqlTsLatestDaoConfig.class, DedicatedEventsJpaDaoConfig.class, DefaultDedicatedJpaDaoConfig.class})
@DaoSqlTest
@TestExecutionListeners({
        DependencyInjectionTestExecutionListener.class,
        DirtiesContextTestExecutionListener.class})
public abstract class AbstractJpaDaoTest {

    @MockitoBean(answers = Answers.RETURNS_MOCKS)
    StatsFactory statsFactory;

}
