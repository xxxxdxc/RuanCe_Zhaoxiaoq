// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.install;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import com.sconnect.server.dao.util.NoSqlTsLatestDao;

@Service
@NoSqlTsLatestDao
@Profile("install")
public class CassandraTsLatestDatabaseSchemaService extends CassandraAbstractDatabaseSchemaService
        implements TsLatestDatabaseSchemaService {
    public CassandraTsLatestDatabaseSchemaService() {
        super("schema-ts-latest.cql");
    }
}
