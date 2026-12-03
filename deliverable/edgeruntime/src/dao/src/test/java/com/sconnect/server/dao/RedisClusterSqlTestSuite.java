// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao;

import org.junit.extensions.cpsuite.ClasspathSuite;
import org.junit.extensions.cpsuite.ClasspathSuite.ClassnameFilters;
import org.junit.runner.RunWith;

@RunWith(ClasspathSuite.class)
@ClassnameFilters(
        //All the same tests using ValKey instead of caffeine.
        {
                "com.sconnect.server.dao.service.*ServiceSqlTest",
        }
)
public class RedisClusterSqlTestSuite extends AbstractRedisClusterContainer {

}
