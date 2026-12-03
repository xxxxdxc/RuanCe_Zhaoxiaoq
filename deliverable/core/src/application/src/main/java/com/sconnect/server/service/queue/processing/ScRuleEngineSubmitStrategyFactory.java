// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue.processing;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.queue.SubmitStrategy;

@Component
@Slf4j
public class ScRuleEngineSubmitStrategyFactory {

    public ScRuleEngineSubmitStrategy newInstance(String name, SubmitStrategy submitStrategy) {
        switch (submitStrategy.getType()) {
            case BURST:
                return new BurstScRuleEngineSubmitStrategy(name);
            case BATCH:
                return new BatchScRuleEngineSubmitStrategy(name, submitStrategy.getBatchSize());
            case SEQUENTIAL_BY_ORIGINATOR:
                return new SequentialByOriginatorIdScRuleEngineSubmitStrategy(name);
            case SEQUENTIAL_BY_TENANT:
                return new SequentialByTenantIdScRuleEngineSubmitStrategy(name);
            case SEQUENTIAL:
                return new SequentialScRuleEngineSubmitStrategy(name);
            default:
                throw new RuntimeException("ScRuleEngineProcessingStrategy with type " + submitStrategy.getType() + " is not supported!");
        }
    }

}
