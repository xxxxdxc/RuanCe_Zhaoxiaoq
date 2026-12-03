// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.provider;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.AgentBulkOperationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToAgentNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeEventNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToHousekeeperServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToUsageStatsServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToVersionControlServiceMsg;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Service
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.TRANSPORT + "'")
public class ScTransportQueueProducerProvider implements ScQueueProducerProvider {

    private static final String NOT_IMPLEMENTED = "Not Implemented! Should not be used by Transport!";

    private final ScTransportQueueFactory scQueueProvider;
    private ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> toRuleEngine;
    private ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> toScCore;
    private ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> toScCoreNotifications;
    private ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> toUsageStats;
    private ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> toHousekeeper;

    public ScTransportQueueProducerProvider(ScTransportQueueFactory scQueueProvider) {
        this.scQueueProvider = scQueueProvider;
    }

    @PostConstruct
    public void init() {
        this.toScCore = scQueueProvider.createScCoreMsgProducer();
        this.toRuleEngine = scQueueProvider.createRuleEngineMsgProducer();
        this.toUsageStats = scQueueProvider.createToUsageStatsServiceMsgProducer();
        this.toScCoreNotifications = scQueueProvider.createScCoreNotificationsMsgProducer();
        this.toHousekeeper = scQueueProvider.createHousekeeperMsgProducer();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToTransportMsg>> getTransportNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> getRuleEngineMsgProducer() {
        return toRuleEngine;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> getScCoreMsgProducer() {
        return toScCore;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreIntegrationMsg>> getScCoreIntegrationMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> getRuleEngineNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> getScCoreNotificationsMsgProducer() {
        return toScCoreNotifications;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToVersionControlServiceMsg>> getScVersionControlMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeMsg>> getScEdgeMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> getScEdgeNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> getScEdgeEventsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToAgentNotificationMsg>> getScAgentNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<AgentBulkOperationMsg>> getScAgentBulkOpsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> getScUsageStatsMsgProducer() {
        return toUsageStats;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> getIntegrationRuleEngineMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> getScIntegrationExecutorNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> getScIntegrationExecutorDownlinkMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> getHousekeeperMsgProducer() {
        return toHousekeeper;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCalculatedFieldMsg>> getCalculatedFieldsMsgProducer() {
        throw new RuntimeException("Not Implemented! Should not be used by Transport!");
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCalculatedFieldNotificationMsg>> getCalculatedFieldsNotificationsMsgProducer() {
        throw new RuntimeException("Not Implemented! Should not be used by Transport!");
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToScReportNotificationMsg>> getScReportNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

}
