// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.session;

import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.service.edge.rpc.session.manager.EdgeGrpcSessionManager;

public abstract class EdgeGrpcSessionDelegate implements EdgeGrpcSessionManager {

    protected abstract EdgeSession getSession();

    @Override
    public void addEventToHighPriorityQueue(EdgeEvent edgeEvent) {
        getSession().addHighPriorityEvent(edgeEvent);
    }

    @Override
    public void startSyncProcess(boolean fullSync) {
        getSession().startSyncProcess(fullSync);
    }
}
