// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.provider;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.AgentBulkOperationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToAgentNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeEventNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToHousekeeperServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToScReportNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToUsageStatsServiceMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToVersionControlServiceMsg;
import com.sconnect.server.queue.ScQueueProducer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;
import com.sconnect.server.queue.util.ScCoreComponent;

@Service
@ScCoreComponent
public class ScCoreQueueProducerProvider implements ScQueueProducerProvider {

    private static final String NOT_IMPLEMENTED = "Not Implemented! Should not be used by SConnect Core!";
    private final ScCoreQueueFactory scQueueProvider;
    private ScQueueProducer<ScProtoQueueMsg<ToTransportMsg>> toTransport;
    private ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> toRuleEngine;
    private ScQueueProducer<ScProtoQueueMsg<ToCoreMsg>> toScCore;
    private ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> toRuleEngineNotifications;
    private ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> toScCoreNotifications;
    private ScQueueProducer<ScProtoQueueMsg<ToEdgeMsg>> toEdge;
    private ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> toEdgeNotifications;
    private ScQueueProducer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> toEdgeEvents;
    private ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> toIntegrationExecutorNotifications;
    private ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> toUsageStats;
    private ScQueueProducer<ScProtoQueueMsg<ToVersionControlServiceMsg>> toVersionControl;
    private ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> toIntegrationRuleEngine;
    private ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> toIntegrationDownlink;
    private ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> toHousekeeper;
    private ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldMsg>> toCalculatedFields;
    private ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> toCalculatedFieldNotifications;
    private ScQueueProducer<ScProtoQueueMsg<ToScReportNotificationMsg>> toScReportNotifications;
    private ScQueueProducer<ScProtoQueueMsg<ToAgentNotificationMsg>> toAgentNotifications;
    private ScQueueProducer<ScProtoQueueMsg<AgentBulkOperationMsg>> toAgentBulkOps;

    public ScCoreQueueProducerProvider(ScCoreQueueFactory scQueueProvider) {
        this.scQueueProvider = scQueueProvider;
    }

    @PostConstruct
    public void init() {
        this.toScCore = scQueueProvider.createScCoreMsgProducer();
        this.toTransport = scQueueProvider.createTransportNotificationsMsgProducer();
        this.toRuleEngine = scQueueProvider.createRuleEngineMsgProducer();
        this.toRuleEngineNotifications = scQueueProvider.createRuleEngineNotificationsMsgProducer();
        this.toScCoreNotifications = scQueueProvider.createScCoreNotificationsMsgProducer();
        this.toIntegrationExecutorNotifications = scQueueProvider.createIntegrationExecutorNotificationsMsgProducer();
        this.toIntegrationDownlink = scQueueProvider.createIntegrationExecutorDownlinkMsgProducer();
        this.toUsageStats = scQueueProvider.createToUsageStatsServiceMsgProducer();
        this.toVersionControl = scQueueProvider.createVersionControlMsgProducer();
        this.toIntegrationRuleEngine = scQueueProvider.createIntegrationRuleEngineMsgProducer();
        this.toHousekeeper = scQueueProvider.createHousekeeperMsgProducer();
        this.toEdge = scQueueProvider.createEdgeMsgProducer();
        this.toEdgeNotifications = scQueueProvider.createEdgeNotificationsMsgProducer();
        this.toEdgeEvents = scQueueProvider.createEdgeEventMsgProducer();
        this.toCalculatedFields = scQueueProvider.createToCalculatedFieldMsgProducer();
        this.toCalculatedFieldNotifications = scQueueProvider.createToCalculatedFieldNotificationMsgProducer();
        this.toScReportNotifications = scQueueProvider.createScReportNotificationsMsgProducer();
        this.toAgentNotifications = scQueueProvider.createAgentNotificationsMsgProducer();
        this.toAgentBulkOps = scQueueProvider.createAgentBulkOpsMsgProducer();
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToTransportMsg>> getTransportNotificationsMsgProducer() {
        return toTransport;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> getRuleEngineMsgProducer() {
        return toRuleEngine;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineNotificationMsg>> getRuleEngineNotificationsMsgProducer() {
        return toRuleEngineNotifications;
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
    public ScQueueProducer<ScProtoQueueMsg<ToCoreNotificationMsg>> getScCoreNotificationsMsgProducer() {
        return toScCoreNotifications;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> getScIntegrationExecutorNotificationsMsgProducer() {
        return toIntegrationExecutorNotifications;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToUsageStatsServiceMsg>> getScUsageStatsMsgProducer() {
        return toUsageStats;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToVersionControlServiceMsg>> getScVersionControlMsgProducer() {
        return toVersionControl;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToHousekeeperServiceMsg>> getHousekeeperMsgProducer() {
        return toHousekeeper;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeMsg>> getScEdgeMsgProducer() {
        return toEdge;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeNotificationMsg>> getScEdgeNotificationsMsgProducer() {
        return toEdgeNotifications;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToEdgeEventNotificationMsg>> getScEdgeEventsMsgProducer() {
        return toEdgeEvents;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToRuleEngineMsg>> getIntegrationRuleEngineMsgProducer() {
        return toIntegrationRuleEngine;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> getScIntegrationExecutorDownlinkMsgProducer() {
        return toIntegrationDownlink;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToAgentNotificationMsg>> getScAgentNotificationsMsgProducer() {
        return toAgentNotifications;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<AgentBulkOperationMsg>> getScAgentBulkOpsMsgProducer() {
        return toAgentBulkOps;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<TransportProtos.ToCalculatedFieldMsg>> getCalculatedFieldsMsgProducer() {
        return toCalculatedFields;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToCalculatedFieldNotificationMsg>> getCalculatedFieldsNotificationsMsgProducer() {
        return toCalculatedFieldNotifications;
    }

    @Override
    public ScQueueProducer<ScProtoQueueMsg<ToScReportNotificationMsg>> getScReportNotificationsMsgProducer() {
        return toScReportNotifications;
    }

}
