// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.install;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import com.sconnect.server.dao.util.NoSqlTsDao;

@Service
@NoSqlTsDao
@Profile("install")
public class CassandraTsDatabaseSchemaService extends CassandraAbstractDatabaseSchemaService
        implements TsDatabaseSchemaService {
    public CassandraTsDatabaseSchemaService() {
        super("schema-ts.cql");
    }
}
