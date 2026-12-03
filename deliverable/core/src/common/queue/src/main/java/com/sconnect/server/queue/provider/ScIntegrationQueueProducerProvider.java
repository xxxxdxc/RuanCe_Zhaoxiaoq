// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.queue.provider;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToHousekeeperServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToUsageStatsServiceMsg;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.util.ScIntegrationExecutorComponent;

@Service
@ScIntegrationExecutorComponent
public class ScIntegrationQueueProducerProvider implements ScQueueProducerProvider {

    private static final String NOT_IMPLEMENTED = "Not Implemented! Should not be used by Integration Executor!";

    private final ScIntegrationExecutorQueueFactory scQueueProvider;
    private ScQueueProducer<ScProtoQueueMsg<ToCoreIntegrationMsg>> toScCore;
    private ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> toScCoreNf;
    private ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> toUsageStats;
    private ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> toHousekeeper;
    private ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> toRuleEngine;

    public ScIntegrationQueueProducerProvider(ScIntegrationExecutorQueueFactory scQueueProvider) {
        this.scQueueProvider = scQueueProvider;
    }

    @PostConstruct
    public void init() {
        this.toScCore = scQueueProvider.createScCoreIntegrationMsgProducer();
        this.toScCoreNf = scQueueProvider.createScCoreNotificationMsgProducer();
        this.toUsageStats = scQueueProvider.createToUsageStatsServiceMsgProducer();
        this.toHousekeeper = scQueueProvider.createHousekeeperMsgProducer();
        this.toRuleEngine = scQueueProvider.createRuleEngineMsgProducer();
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
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> getRuleEngineNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> getScCoreMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreIntegrationMsg>> getScCoreIntegrationMsgProducer() {
        return toScCore;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> getScCoreNotificationsMsgProducer() {
        return toScCoreNf;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> getScUsageStatsMsgProducer() {
        return toUsageStats;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToVersionControlServiceMsg>> getScVersionControlMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> getIntegrationRuleEngineMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToEdgeMsg>> getScEdgeMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToEdgeNotificationMsg>> getScEdgeNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToEdgeEventNotificationMsg>> getScEdgeEventsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCalculatedFieldMsg>> getCalculatedFieldsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCalculatedFieldNotificationMsg>> getCalculatedFieldsNotificationsMsgProducer() {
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
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToScReportNotificationMsg>> getScReportNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToAgentNotificationMsg>> getScAgentNotificationsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.AgentBulkOperationMsg>> getScAgentBulkOpsMsgProducer() {
        throw new RuntimeException(NOT_IMPLEMENTED);
    }

}
