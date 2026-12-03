// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue.processing;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

import java.util.UUID;
import java.util.function.BiConsumer;

@Slf4j
public class BurstScRuleEngineSubmitStrategy extends AbstractScRuleEngineSubmitStrategy {

    public BurstScRuleEngineSubmitStrategy(String queueName) {
        super(queueName);
    }

    @Override
    public void submitAttempt(BiConsumer<UUID, ScProtoQueueMsg<TransportProtos.ToRuleEngineMsg>> msgConsumer) {
        if (log.isDebugEnabled()) {
            log.debug("[{}] submitting [{}] messages to rule engine", queueName, orderedMsgList.size());
        }
        orderedMsgList.forEach(pair -> msgConsumer.accept(pair.uuid(), pair.msg()));
    }

    @Override
    protected void doOnSuccess(UUID id) {

    }
}
