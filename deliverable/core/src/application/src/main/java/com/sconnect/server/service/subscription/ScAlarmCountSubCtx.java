// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.subscription;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.query.AlarmCountQuery;
import com.sconnect.server.common.data.query.EntityData;
import com.sconnect.server.common.data.query.EntityDataPageLink;
import com.sconnect.server.common.data.query.EntityDataQuery;
import com.sconnect.server.common.data.query.EntityDataSortOrder;
import com.sconnect.server.common.data.query.EntityKey;
import com.sconnect.server.common.data.query.EntityKeyType;
import com.sconnect.server.dao.alarm.AlarmService;
import com.sconnect.server.dao.attributes.AttributesService;
import com.sconnect.server.dao.entity.EntityService;
import com.sconnect.server.dao.model.ModelConstants;
import com.sconnect.server.service.ws.WebSocketService;
import com.sconnect.server.service.ws.WebSocketSessionRef;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AlarmCountUpdate;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@ToString(callSuper = true)
public class ScAlarmCountSubCtx extends ScAbstractEntityQuerySubCtx<AlarmCountQuery> {

    private final AlarmService alarmService;

    protected final Map<Integer, EntityId> subToEntityIdMap;

    @Getter
    private LinkedHashSet<EntityId> entitiesIds;

    private final int maxEntitiesPerAlarmSubscription;

    private final int maxAlarmQueriesPerRefreshInterval;

    @Getter
    @Setter
    private volatile int result;

    @Getter
    @Setter
    private boolean tooManyEntities;

    private int alarmCountInvocationAttempts;

    public ScAlarmCountSubCtx(String serviceId, WebSocketService wsService,
                              EntityService entityService, ScLocalSubscriptionService localSubscriptionService,
                              AttributesService attributesService, SubscriptionServiceStatistics stats, AlarmService alarmService,
                              WebSocketSessionRef sessionRef, int cmdId, int maxEntitiesPerAlarmSubscription, int maxAlarmQueriesPerRefreshInterval) {
        super(serviceId, wsService, entityService, localSubscriptionService, attributesService, stats, sessionRef, cmdId);
        this.alarmService = alarmService;
        this.subToEntityIdMap = new ConcurrentHashMap<>();
        this.maxEntitiesPerAlarmSubscription = maxEntitiesPerAlarmSubscription;
        this.maxAlarmQueriesPerRefreshInterval = maxAlarmQueriesPerRefreshInterval;
        this.entitiesIds = null;
    }

    @Override
    public void clearSubscriptions() {
        clearAlarmSubscriptions();
    }

    @Override
    public void fetchData() {
        resetInvocationCounter();
        if (query.getEntityFilter() != null) {
            entitiesIds = new LinkedHashSet<>();
            log.trace("[{}] Fetching data: {}", cmdId, alarmCountInvocationAttempts);
            PageData<EntityData> data = entityService.findEntityDataByQuery(getTenantId(), getCustomerId(), getMergedUserPermissions(), buildEntityDataQuery());
            entitiesIds.clear();
            tooManyEntities = data.hasNext();
            for (EntityData entityData : data.getData()) {
                entitiesIds.add(entityData.getEntityId());
            }
        }
    }

    @Override
    protected void update() {
        resetInvocationCounter();
        fetchAlarmCount();
    }

    @Override
    public boolean isDynamic() {
        return true;
    }

    public void fetchAlarmCount() {
        alarmCountInvocationAttempts++;
        log.trace("[{}] Fetching alarms: {}", cmdId, alarmCountInvocationAttempts);
        if (alarmCountInvocationAttempts <= maxAlarmQueriesPerRefreshInterval) {
            int newCount = (int) alarmService.countAlarmsByQuery(getTenantId(), getCustomerId(), getMergedUserPermissions(), query, entitiesIds);
            if (newCount != result) {
                result = newCount;
                sendWsMsg(new AlarmCountUpdate(cmdId, result));
            }
        } else {
            log.trace("[{}] Ignore alarm count fetch due to rate limit: [{}] of maximum [{}]", cmdId, alarmCountInvocationAttempts, maxAlarmQueriesPerRefreshInterval);
        }
    }

    public void doFetchAlarmCount() {
        result = (int) alarmService.countAlarmsByQuery(getTenantId(), getCustomerId(), getMergedUserPermissions(), query, entitiesIds);
        sendWsMsg(new AlarmCountUpdate(cmdId, result));
    }

    private EntityDataQuery buildEntityDataQuery() {
        EntityDataPageLink edpl = new EntityDataPageLink(maxEntitiesPerAlarmSubscription, 0, null,
                new EntityDataSortOrder(new EntityKey(EntityKeyType.ENTITY_FIELD, ModelConstants.CREATED_TIME_PROPERTY)));
        return new EntityDataQuery(query.getEntityFilter(), edpl, null, null, query.getKeyFilters(), query.getKeyFiltersOperationOrDefault());
    }

    private void resetInvocationCounter() {
        alarmCountInvocationAttempts = 0;
    }

    public void createAlarmSubscriptions() {
        for (EntityId entityId : entitiesIds) {
            createAlarmSubscriptionForEntity(entityId);
        }
    }

    private void createAlarmSubscriptionForEntity(EntityId entityId) {
        int subIdx = sessionRef.getSessionSubIdSeq().incrementAndGet();
        subToEntityIdMap.put(subIdx, entityId);
        log.trace("[{}][{}][{}] Creating alarms subscription for [{}] ", serviceId, cmdId, subIdx, entityId);
        ScAlarmsSubscription subscription = ScAlarmsSubscription.builder()
                .serviceId(serviceId)
                .sessionId(sessionRef.getSessionId())
                .subscriptionId(subIdx)
                .tenantId(sessionRef.getSecurityCtx().getTenantId())
                .entityId(entityId)
                .updateProcessor((sub, update) -> fetchAlarmCount())
                .build();
        localSubscriptionService.addSubscription(subscription, sessionRef);
    }

    public void clearAlarmSubscriptions() {
        if (subToEntityIdMap != null) {
            for (Integer subId : subToEntityIdMap.keySet()) {
                localSubscriptionService.cancelSubscription(getTenantId(), getSessionId(), subId);
            }
            subToEntityIdMap.clear();
        }
    }

}
