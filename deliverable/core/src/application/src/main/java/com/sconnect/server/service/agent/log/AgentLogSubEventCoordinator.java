// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.log;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.agent.AgentAppUnitInfo;
import com.sconnect.server.common.data.id.AgentAppUnitId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.agent.AgentAppUnitService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.subscription.SubEventObserver;
import com.sconnect.server.service.subscription.ScAgentUnitRemoteSubsInfo;
import com.sconnect.server.service.subscription.ScAgentUnitRemoteSubsInfo.ScAgentUnitSubsUpdateInfo;
import com.sconnect.server.service.subscription.ScEntityRemoteSubsInfo;
import com.sconnect.server.service.subscription.ScEntityRemoteSubsInfo.ScEntitySubsUpdateInfo;
import com.sconnect.server.service.subscription.ScEntitySubEvent;

import java.util.function.Supplier;

@Slf4j
@ScCoreComponent
@Component
@RequiredArgsConstructor
public class AgentLogSubEventCoordinator implements SubEventObserver {

    private final AgentAppUnitService unitService;
    private final ScClusterService scClusterService;

    @Override
    public EntityType entityType() {
        return EntityType.AGENT_APP_UNIT;
    }

    @Override
    public ScEntityRemoteSubsInfo createSubsInfo(TenantId tenantId, EntityId entityId) {
        return new ScAgentUnitRemoteSubsInfo(tenantId, entityId);
    }

    @Override
    public void onSubEvent(ScEntitySubEvent event, ScEntitySubsUpdateInfo subsUpdateInfo,
                           Supplier<ScEntityRemoteSubsInfo> committedSubsInfo) {
        onLogSubsChange(event.getTenantId(), event.getEntityId(), subsUpdateInfo, committedSubsInfo);
    }

    @Override
    public void onSubsRemoved(TenantId tenantId, EntityId entityId, ScEntitySubsUpdateInfo subsUpdateInfo,
                              Supplier<ScEntityRemoteSubsInfo> committedSubsInfo) {
        onLogSubsChange(tenantId, entityId, subsUpdateInfo, committedSubsInfo);
    }

    private void onLogSubsChange(TenantId tenantId, EntityId entityId, ScEntitySubsUpdateInfo subsUpdateInfo,
                                 Supplier<ScEntityRemoteSubsInfo> committedSubsInfo) {
        if (!(subsUpdateInfo instanceof ScAgentUnitSubsUpdateInfo updInfo)) {
            log.warn("[{}] Expected ScAgentUnitSubsUpdateInfo but got {}",
                    entityId, subsUpdateInfo.getClass().getSimpleName());
            return;
        }
        if (updInfo.isDuplicate()) {
            return;
        }
        boolean isEmptyLogSubsBeforeEvent = updInfo.isEmptyLogSubsBeforeEvent();
        boolean isEmptyLogSubsAfterEvent = updInfo.isEmptyLogSubsAfterEvent();
        boolean firstSub = isEmptyLogSubsBeforeEvent && !isEmptyLogSubsAfterEvent;
        boolean lastSub = !isEmptyLogSubsBeforeEvent && isEmptyLogSubsAfterEvent;
        if (!firstSub && !lastSub) {
            return;
        }
        AgentAppUnitId unitId = (AgentAppUnitId) entityId;
        AgentAppUnitInfo info = unitService.findAgentAppUnitInfoById(tenantId, unitId);
        if (info == null || info.getAgentId() == null) {
            log.warn("[{}] Cannot resolve unit info for {}; dropping log stream {}",
                    tenantId, unitId, lastSub ? "Stop" : "Start");
            return;
        }
        sendLogStreamRequest(tenantId, info, lastSub);
        correctIfLogSubsChanged(tenantId, info, lastSub, committedSubsInfo);
    }

    /**
     * The transition above was computed under the subscriptions lock, but this observer runs after the lock is
     * released, so a concurrent event may have already moved the log subscriptions the other way. Re-reads the
     * committed state and, if it disagrees with the request just sent, sends the opposite one — so the last
     * request on the wire always matches the committed state, whichever order the two arrive in at the agent.
     * The correction duplicates the request the concurrent event already sent; that is harmless only because
     * Start on a running stream and Stop on an absent one are both no-ops on the agent.
     */
    private void correctIfLogSubsChanged(TenantId tenantId, AgentAppUnitInfo info, boolean stopSent,
                                         Supplier<ScEntityRemoteSubsInfo> committedSubsInfo) {
        boolean hasLogSubs = committedSubsInfo.get() instanceof ScAgentUnitRemoteSubsInfo unitSubsInfo
                && unitSubsInfo.coversLogs();
        if (hasLogSubs != stopSent) {
            return;
        }
        log.info("[{}][{}] Log subscriptions are {} after sending {}; sending {}", tenantId, info.getId(),
                hasLogSubs ? "present" : "gone", stopSent ? "Stop" : "Start", stopSent ? "Start" : "Stop");
        sendLogStreamRequest(tenantId, info, !stopSent);
    }

    private void sendLogStreamRequest(TenantId tenantId, AgentAppUnitInfo info, boolean stop) {
        if (stop) {
            scClusterService.stopAgentLogStream(tenantId, info);
        } else {
            scClusterService.startAgentLogStream(tenantId, info);
        }
    }
}
