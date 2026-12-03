// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.subscription;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.entity.EntityService;
import com.sconnect.server.service.ws.WebSocketService;
import com.sconnect.server.service.ws.WebSocketSessionRef;
import com.sconnect.server.service.ws.telemetry.cmd.v2.EntityCountUpdate;

@Slf4j
public class ScEntityCountSubCtx extends ScAbstractEntityQuerySubCtx<EntityCountQuery> {

    private volatile int result;

    public ScEntityCountSubCtx(String serviceId, WebSocketService wsService, EntityService entityService,
                               ScLocalSubscriptionService localSubscriptionService, AttributesService attributesService,
                               SubscriptionServiceStatistics stats, WebSocketSessionRef sessionRef, int cmdId) {
        super(serviceId, wsService, entityService, localSubscriptionService, attributesService, stats, sessionRef, cmdId);
    }

    @Override
    public void fetchData() {
        result = (int) entityService.countEntitiesByQuery(getTenantId(), getCustomerId(), getMergedUserPermissions(), query);
        sendWsMsg(new EntityCountUpdate(cmdId, result));
    }

    @Override
    protected void update() {
        int newCount = (int) entityService.countEntitiesByQuery(getTenantId(), getCustomerId(), getMergedUserPermissions(), query);
        if (newCount != result) {
            result = newCount;
            sendWsMsg(new EntityCountUpdate(cmdId, result));
        }
    }

    @Override
    public boolean isDynamic() {
        return true;
    }
}
