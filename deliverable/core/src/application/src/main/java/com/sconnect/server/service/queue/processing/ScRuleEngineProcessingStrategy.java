// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue.processing;

public interface ScRuleEngineProcessingStrategy {

    boolean isSkipTimeoutMsgs();

    ScRuleEngineProcessingDecision analyze(ScRuleEngineProcessingResult result);

}
