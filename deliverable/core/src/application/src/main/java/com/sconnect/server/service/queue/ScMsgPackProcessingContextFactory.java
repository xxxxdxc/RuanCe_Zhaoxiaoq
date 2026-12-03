// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue;

import org.springframework.stereotype.Component;
import com.sconnect.server.service.queue.processing.ScRuleEngineSubmitStrategy;

public interface ScMsgPackProcessingContextFactory {

    ScMsgPackProcessingContext create(String queueName, ScRuleEngineSubmitStrategy submitStrategy, boolean skipTimeouts);

    @Component
    class DefaultScMsgPackProcessingContextFactory implements ScMsgPackProcessingContextFactory {

        @Override
        public ScMsgPackProcessingContext create(String queueName, ScRuleEngineSubmitStrategy submitStrategy, boolean skipTimeouts) {
            return new ScMsgPackProcessingContext(queueName, submitStrategy, skipTimeouts);
        }

    }

}
