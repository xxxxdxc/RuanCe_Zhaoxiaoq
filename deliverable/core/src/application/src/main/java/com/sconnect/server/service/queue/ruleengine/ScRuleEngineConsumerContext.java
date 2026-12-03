// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue.ruleengine;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.queue.ScQueueAdmin;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.queue.provider.ScRuleEngineQueueFactory;
import com.sconnect.server.queue.util.ScRuleEngineComponent;
import com.sconnect.server.service.queue.processing.ScRuleEngineProcessingStrategyFactory;
import com.sconnect.server.service.queue.processing.ScRuleEngineSubmitStrategyFactory;
import com.sconnect.server.service.stats.RuleEngineStatisticsService;

@Component
@ScRuleEngineComponent
@Slf4j
@Data
public class ScRuleEngineConsumerContext {

    @Value("${queue.rule-engine.poll-interval}")
    private long pollDuration;
    @Value("${queue.rule-engine.pack-processing-timeout}")
    private long packProcessingTimeout;
    @Value("${queue.rule-engine.stats.enabled:true}")
    private boolean statsEnabled;
    @Value("${queue.rule-engine.prometheus-stats.enabled:false}")
    private boolean prometheusStatsEnabled;
    @Value("${queue.rule-engine.topic-deletion-delay:15}")
    private int topicDeletionDelayInSec;
    @Value("${queue.rule-engine.management-thread-pool-size:12}")
    private int mgmtThreadPoolSize;

    private final ActorSystemContext actorContext;
    private final StatsFactory statsFactory;
    private final ScRuleEngineSubmitStrategyFactory submitStrategyFactory;
    private final ScRuleEngineProcessingStrategyFactory processingStrategyFactory;
    private final ScRuleEngineQueueFactory queueFactory;
    private final RuleEngineStatisticsService statisticsService;
    private final ScServiceInfoProvider serviceInfoProvider;
    private final PartitionService partitionService;
    private final ScQueueProducerProvider producerProvider;
    private final ScQueueAdmin queueAdmin;

}
