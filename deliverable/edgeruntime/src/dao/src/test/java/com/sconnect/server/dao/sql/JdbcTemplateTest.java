// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.sql;

import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import com.sconnect.server.dao.AbstractJpaDaoTest;

import static org.junit.jupiter.api.Assertions.assertThrows;

@TestPropertySource(properties = {
        "spring.jpa.properties.jakarta.persistence.query.timeout=500"
})
public class JdbcTemplateTest extends AbstractJpaDaoTest {

    @Autowired
    private NamedParameterJdbcTemplate jdbcTemplate;

    @Test
    public void queryTimeoutTest() {
        assertThrows(QueryTimeoutException.class, () -> jdbcTemplate.query("SELECT pg_sleep(10)", rs -> {}));
    }
}
