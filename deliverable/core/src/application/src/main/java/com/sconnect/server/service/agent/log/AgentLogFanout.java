// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.log;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import com.sconnect.server.agent.util.AgentProtoUtils;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.cache.logexternal.LogChunkBuffer;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.agent.AgentAppUnit;
import com.sconnect.server.common.data.agent.AgentAppUnitType;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.dao.agent.AgentAppUnitService;
import com.sconnect.server.gen.agent.v1.AgentLogChunk;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.service.agent.AgentGrpcService;
import com.sconnect.server.service.agent.session.AgentSessionState;
import com.sconnect.server.service.subscription.SubscriptionManagerService;
import com.sconnect.server.service.subscription.ScSubscriptionUtils;

@Component
@ScCoreComponent
@RequiredArgsConstructor
@Slf4j
public class AgentLogFanout {

    @Lazy
    private final AgentGrpcService agentGrpcService;
    private final AgentAppUnitService unitService;
    private final LogChunkBuffer logChunkBuffer;
    private final SubscriptionManagerService subscriptionManagerService;
    private final PartitionService partitionService;
    private final ScClusterService clusterService;

    public void fanout(AgentSessionState session, AgentLogChunk chunk) {
        if (chunk.getLinesCount() == 0 && chunk.getDropped() <= 0) {
            return;
        }
        TenantId tenantId = session.getTenantId();
        AgentAppUnit unit = unitService.findByAgentAndProjectAndIdentifier(
                tenantId, session.getAgentId(), chunk.getProjectName(), chunk.getUnitId(), AgentAppUnitType.CONTAINER);
        if (unit == null) {
            log.debug("[{}] No AgentAppUnit for agent {} project {} unit {}",
                    tenantId, session.getAgentId(), chunk.getProjectName(), chunk.getUnitId());
            agentGrpcService.stopLogStream(session.getAgentId(), chunk.getProjectName(), chunk.getUnitId());
            return;
        }
        long seq = logChunkBuffer.append(tenantId, unit.getId(), AgentProtoUtils.fromProto(chunk));
        forwardWatermark(tenantId, unit.getId(), seq);
    }

    private void forwardWatermark(TenantId tenantId, EntityId unitId, long latestSeq) {
        TopicPartitionInfo tpi = partitionService.resolve(ServiceType.SC_CORE, tenantId, unitId);
        if (tpi.isMyPartition()) {
            subscriptionManagerService.onLogStreamUpdate(tenantId, unitId, latestSeq, ScCallback.EMPTY);
        } else {
            clusterService.pushMsgToCore(tpi, unitId.getId(),
                    ScSubscriptionUtils.toLogStreamUpdateProto(tenantId, unitId, latestSeq), null);
        }
    }
}
