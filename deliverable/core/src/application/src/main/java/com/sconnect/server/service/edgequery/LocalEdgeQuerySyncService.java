// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edgequery;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.server.edgequery.util.EdgeQueryRocksDb;

@Service
@RequiredArgsConstructor
@ConditionalOnExpression("'${queue.edgeQuery.sync.enabled:true}' == 'true' && '${queue.type:null}' == 'in-memory'")
public class LocalEdgeQuerySyncService extends EdgeQuerySyncService {

    private final EdgeQueryRocksDb db;

    @Override
    public boolean isSyncNeeded() {
        return db.isNew();
    }

}
