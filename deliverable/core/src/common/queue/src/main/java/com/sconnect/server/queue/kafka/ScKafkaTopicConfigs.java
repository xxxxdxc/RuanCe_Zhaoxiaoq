// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.queue.kafka;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.sconnect.server.queue.util.PropertyUtils;
import com.sconnect.server.queue.util.ScKafkaComponent;

import java.util.Map;

@Component
@ScKafkaComponent
public class ScKafkaTopicConfigs {

    public static final String NUM_PARTITIONS_SETTING = "partitions";

    @Value("${queue.kafka.topic-properties.core:}")
    private String coreProperties;
    @Value("${queue.kafka.topic-properties.rule-engine:}")
    private String ruleEngineProperties;
    @Value("${queue.kafka.topic-properties.transport-api:}")
    private String transportApiProperties;
    @Value("${queue.kafka.topic-properties.integration-api:}")
    private String integrationApiProperties;
    @Value("${queue.kafka.topic-properties.notifications:}")
    private String notificationsProperties;
    @Value("${queue.kafka.topic-properties.scriptexecutor:}")
    private String jsExecutorProperties;
    @Value("${queue.kafka.topic-properties.ota-updates:}")
    private String fwUpdatesProperties;
    @Value("${queue.kafka.topic-properties.version-control:}")
    private String vcProperties;
    @Value("${queue.kafka.topic-properties.edge:}")
    private String edgeProperties;
    @Value("${queue.kafka.topic-properties.edge-event:}")
    private String edgeEventProperties;
    @Value("${queue.kafka.topic-properties.housekeeper:}")
    private String housekeeperProperties;
    @Value("${queue.kafka.topic-properties.housekeeper-reprocessing:}")
    private String housekeeperReprocessingProperties;
    @Value("${queue.kafka.topic-properties.calculated-field:}")
    private String calculatedFieldProperties;
    @Value("${queue.kafka.topic-properties.calculated-field-state:}")
    private String calculatedFieldStateProperties;
    @Value("${queue.kafka.topic-properties.edgeQuery-events:}")
    private String edgeQueryEventsProperties;
    @Value("${queue.kafka.topic-properties.edgeQuery-requests:}")
    private String edgeQueryRequestsProperties;
    @Value("${queue.kafka.topic-properties.edgeQuery-state:}")
    private String edgeQueryStateProperties;
    @Value("${queue.kafka.topic-properties.tasks:}")
    private String tasksProperties;
    @Value("${queue.kafka.topic-properties.agent-bulk-ops:}")
    private String agentBulkOpsProperties;

    @Getter
    private Map<String, String> coreConfigs;
    @Getter
    private Map<String, String> ruleEngineConfigs;
    @Getter
    private Map<String, String> transportApiRequestConfigs;
    @Getter
    private Map<String, String> transportApiResponseConfigs;
    @Getter
    private Map<String, String> integrationApiRequestConfigs;
    @Getter
    private Map<String, String> integrationApiResponseConfigs;
    @Getter
    private Map<String, String> notificationsConfigs;
    @Getter
    private Map<String, String> jsExecutorRequestConfigs;
    @Getter
    private Map<String, String> jsExecutorResponseConfigs;
    @Getter
    private Map<String, String> fwUpdatesConfigs;
    @Getter
    private Map<String, String> vcConfigs;
    @Getter
    private Map<String, String> housekeeperConfigs;
    @Getter
    private Map<String, String> housekeeperReprocessingConfigs;
    @Getter
    private Map<String, String> edgeConfigs;
    @Getter
    private Map<String, String> edgeEventConfigs;
    @Getter
    private Map<String, String> calculatedFieldConfigs;
    @Getter
    private Map<String, String>  calculatedFieldStateConfigs;
    @Getter
    private Map<String, String> edgeQueryEventsConfigs;
    @Getter
    private Map<String, String> edgeQueryRequestsConfigs;
    @Getter
    private Map<String, String> edgeQueryStateConfigs;
    @Getter
    private Map<String, String> tasksConfigs;
    @Getter
    private Map<String, String> agentBulkOpsConfigs;

    @PostConstruct
    private void init() {
        coreConfigs = PropertyUtils.getProps(coreProperties);
        ruleEngineConfigs = PropertyUtils.getProps(ruleEngineProperties);
        transportApiRequestConfigs = PropertyUtils.getProps(transportApiProperties);
        transportApiResponseConfigs = PropertyUtils.getProps(transportApiProperties);
        transportApiResponseConfigs.put(NUM_PARTITIONS_SETTING, "1");
        integrationApiRequestConfigs = PropertyUtils.getProps(integrationApiProperties);
        integrationApiResponseConfigs = PropertyUtils.getProps(integrationApiProperties);
        integrationApiResponseConfigs.put(NUM_PARTITIONS_SETTING, "1");
        notificationsConfigs = PropertyUtils.getProps(notificationsProperties);
        jsExecutorRequestConfigs = PropertyUtils.getProps(jsExecutorProperties);
        jsExecutorResponseConfigs = PropertyUtils.getProps(jsExecutorProperties);
        jsExecutorResponseConfigs.put(NUM_PARTITIONS_SETTING, "1");
        fwUpdatesConfigs = PropertyUtils.getProps(fwUpdatesProperties);
        vcConfigs = PropertyUtils.getProps(vcProperties);
        housekeeperConfigs = PropertyUtils.getProps(housekeeperProperties);
        housekeeperReprocessingConfigs = PropertyUtils.getProps(housekeeperReprocessingProperties);
        edgeConfigs = PropertyUtils.getProps(edgeProperties);
        edgeEventConfigs = PropertyUtils.getProps(edgeEventProperties);
        calculatedFieldConfigs = PropertyUtils.getProps(calculatedFieldProperties);
        calculatedFieldStateConfigs = PropertyUtils.getProps(calculatedFieldStateProperties);
        edgeQueryEventsConfigs = PropertyUtils.getProps(edgeQueryEventsProperties);
        edgeQueryRequestsConfigs = PropertyUtils.getProps(edgeQueryRequestsProperties);
        edgeQueryStateConfigs = PropertyUtils.getProps(edgeQueryStateProperties);
        tasksConfigs = PropertyUtils.getProps(tasksProperties);
        agentBulkOpsConfigs = PropertyUtils.getProps(agentBulkOpsProperties);
    }

}
