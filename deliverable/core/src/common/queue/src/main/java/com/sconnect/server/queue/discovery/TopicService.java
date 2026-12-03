// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.discovery;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.ConcurrentReferenceHashMap;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.queue.ServiceType;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class TopicService {

    @Value("${queue.prefix:}")
    private String prefix;

    @Value("${queue.core.notifications-topic:sc_core.notifications}")
    private String scCoreNotificationsTopic;

    @Value("${queue.rule-engine.notifications-topic:sc_rule_engine.notifications}")
    private String scRuleEngineNotificationsTopic;

    @Value("${queue.transport.notifications-topic:sc_transport.notifications}")
    private String scTransportNotificationsTopic;

    @Value("${queue.edge.notifications-topic:sc_edge.notifications}")
    private String scEdgeNotificationsTopic;

    @Value("${queue.edge.event-notifications-topic:sc_edge_event.notifications}")
    private String scEdgeEventNotificationsTopic;

    @Value("${queue.calculated-fields.notifications-topic:calculated_field.notifications}")
    private String scCalculatedFieldNotificationsTopic;

    @Value("${queue.integration.notifications-topic:sc_integration_executor.notifications}")
    private String scIntegrationExecutorNotificationsTopic;

    @Value("${queue.report.notifications_topic:sc_report.notifications}")
    private String scReportNotificationsTopic;

    @Value("${queue.agent.notifications-topic:sc_agent.notifications}")
    private String scAgentNotificationsTopic;

    @Value("${queue.agent.bulk-ops-topic:sc_agent_bulk_ops}")
    private String scAgentBulkOpsTopic;

    private final ConcurrentMap<String, TopicPartitionInfo> scCoreNotificationTopics = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, TopicPartitionInfo> scRuleEngineNotificationTopics = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, TopicPartitionInfo> scEdgeNotificationTopics = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, TopicPartitionInfo> scCalculatedFieldNotificationTopics = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, TopicPartitionInfo> scIntegrationExecutorNotificationTopics = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, TopicPartitionInfo> scReportNotificationTopics = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, TopicPartitionInfo> scAgentNotificationTopics = new ConcurrentHashMap<>();
    private final ConcurrentReferenceHashMap<EdgeId, TopicPartitionInfo> scEdgeEventsNotificationTopics = new ConcurrentReferenceHashMap<>();

    /**
     * Each Service should start a consumer for messages that target individual service instance based on serviceId.
     * This topic is likely to have single partition, and is always assigned to the service.
     * @param serviceType
     * @param serviceId
     * @return
     */
    public TopicPartitionInfo getNotificationsTopic(ServiceType serviceType, String serviceId) {
        return switch (serviceType) {
            case SC_CORE -> scCoreNotificationTopics.computeIfAbsent(serviceId,
                    id -> buildNotificationsTopicPartitionInfo(scCoreNotificationsTopic, serviceId));
            case SC_RULE_ENGINE -> scRuleEngineNotificationTopics.computeIfAbsent(serviceId,
                    id -> buildNotificationsTopicPartitionInfo(scRuleEngineNotificationsTopic, serviceId));
            case SC_TRANSPORT -> buildNotificationsTopicPartitionInfo(scTransportNotificationsTopic, serviceId);
            case SC_INTEGRATION_EXECUTOR -> scIntegrationExecutorNotificationTopics.computeIfAbsent(serviceId,
                    id -> buildNotificationsTopicPartitionInfo(scIntegrationExecutorNotificationsTopic, serviceId));
            case SC_REPORT -> scReportNotificationTopics.computeIfAbsent(serviceId,
                    id -> buildNotificationsTopicPartitionInfo(scReportNotificationsTopic, serviceId));
            default -> throw new IllegalStateException("Unexpected service type: " + serviceType);
        };
    }

    private TopicPartitionInfo buildNotificationsTopicPartitionInfo(String topic, String serviceId) {
        return buildTopicPartitionInfo(buildNotificationTopicName(topic, serviceId), null, null, false);
    }

    public TopicPartitionInfo buildTopicPartitionInfo(String topic, TenantId tenantId, Integer partition, boolean myPartition) {
        return new TopicPartitionInfo(buildTopicName(topic), tenantId, partition, myPartition);
    }

    public TopicPartitionInfo getEdgeNotificationsTopic(String serviceId) {
        return scEdgeNotificationTopics.computeIfAbsent(serviceId, id -> buildEdgeNotificationsTopicPartitionInfo(serviceId));
    }

    private TopicPartitionInfo buildEdgeNotificationsTopicPartitionInfo(String serviceId) {
        return buildTopicPartitionInfo(buildNotificationTopicName(scEdgeNotificationsTopic, serviceId), null, null, false);
    }

    public TopicPartitionInfo getAgentNotificationsTopic(String serviceId) {
        return scAgentNotificationTopics.computeIfAbsent(serviceId, id -> buildNotificationsTopicPartitionInfo(scAgentNotificationsTopic, serviceId));
    }

    /**
     * Returns a shared work queue topic for agent bulk operations.
     * Currently, uses a flat Kafka topic with consumer group assignment (no hash-based SC-partitioning).
     * If per-tenant/per-profile local state is needed in the future, consider migrating to
     * HashPartitionService-based routing — the proto already carries tenantId and the target profile ids.
     */
    public TopicPartitionInfo getAgentBulkOpsTopic() {
        return buildTopicPartitionInfo(scAgentBulkOpsTopic, null, null, true);
    }

    public TopicPartitionInfo getCalculatedFieldNotificationsTopic(String serviceId) {
        return scCalculatedFieldNotificationTopics.computeIfAbsent(serviceId, id -> buildNotificationsTopicPartitionInfo(scCalculatedFieldNotificationsTopic, serviceId));
    }

    public TopicPartitionInfo getEdgeEventNotificationsTopic(TenantId tenantId, EdgeId edgeId) {
        return scEdgeEventsNotificationTopics.computeIfAbsent(edgeId, id -> buildEdgeEventNotificationsTopicPartitionInfo(tenantId, edgeId));
    }

    public TopicPartitionInfo buildEdgeEventNotificationsTopicPartitionInfo(TenantId tenantId, EdgeId edgeId) {
        return buildTopicPartitionInfo(scEdgeEventNotificationsTopic + "." + tenantId + "." + edgeId, null, null, false);
    }

    public String buildTopicName(String topic) {
        if (topic == null) {
            return null;
        }
        return prefix.isBlank() ? topic : prefix + "." + topic;
    }

    private String buildNotificationTopicName(String topic, String serviceId) {
        return topic + "." + serviceId;
    }

    public String buildConsumerGroupId(String servicePrefix, TenantId tenantId, String queueName, Integer partitionId) {
        return this.buildTopicName(
                servicePrefix + queueName
                + (tenantId.isSysTenantId() ? "" : ("-isolated-" + tenantId))
                + "-consumer"
                + suffix(partitionId));
    }

    String suffix(Integer partitionId) {
        return partitionId == null ? "" : "-" + partitionId;
    }

}
