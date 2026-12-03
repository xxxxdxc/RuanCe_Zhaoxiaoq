// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.subscription;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.permission.MergedUserPermissions;
import com.sconnect.server.common.data.query.ComplexFilterPredicate;
import com.sconnect.server.common.data.query.DynamicValue;
import com.sconnect.server.common.data.query.DynamicValueSourceType;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.common.data.query.FilterPredicateType;
import com.sconnect.server.common.data.query.KeyFilter;
import com.sconnect.server.common.data.query.KeyFilterPredicate;
import com.sconnect.server.common.data.query.SimpleKeyFilterPredicate;
import com.sconnect.server.common.data.query.TsValue;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.entity.EntityService;
import com.sconnect.server.service.ws.WebSocketService;
import com.sconnect.server.service.ws.WebSocketSessionRef;
import com.sconnect.server.service.ws.telemetry.cmd.v2.CmdUpdate;
import com.sconnect.server.service.ws.telemetry.sub.TelemetrySubscriptionUpdate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Data
public abstract class ScAbstractSubCtx {

    @Getter
    protected final Lock wsLock = new ReentrantLock(true);
    protected final String serviceId;
    protected final SubscriptionServiceStatistics stats;
    private final WebSocketService wsService;
    protected final ScLocalSubscriptionService localSubscriptionService;
    protected final WebSocketSessionRef sessionRef;
    protected final int cmdId;
    protected volatile boolean stopped;
    @Getter
    protected long createdTime;

    public ScAbstractSubCtx(String serviceId, WebSocketService wsService,
                            ScLocalSubscriptionService localSubscriptionService,
                            SubscriptionServiceStatistics stats,
                            WebSocketSessionRef sessionRef, int cmdId) {
        this.createdTime = System.currentTimeMillis();
        this.serviceId = serviceId;
        this.wsService = wsService;
        this.localSubscriptionService = localSubscriptionService;
        this.stats = stats;
        this.sessionRef = sessionRef;
        this.cmdId = cmdId;
    }

    public abstract boolean isDynamic();

    public void stop() {
        stopped = true;
    }

    public String getSessionId() {
        return sessionRef.getSessionId();
    }

    public TenantId getTenantId() {
        return sessionRef.getSecurityCtx().getTenantId();
    }

    public CustomerId getCustomerId() {
        return sessionRef.getSecurityCtx().getCustomerId();
    }

    public UserId getUserId() {
        return sessionRef.getSecurityCtx().getId();
    }

    public EntityId getOwnerId() {
        return sessionRef.getSecurityCtx().getOwnerId();
    }

    public MergedUserPermissions getMergedUserPermissions() {
        return sessionRef.getSecurityCtx().getUserPermissions();
    }

    public void sendWsMsg(CmdUpdate update) {
        wsLock.lock();
        try {
            wsService.sendUpdate(sessionRef.getSessionId(), update);
        } finally {
            wsLock.unlock();
        }
    }

}
