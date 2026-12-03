// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.stats;

import com.sconnect.server.service.queue.ScRuleEngineConsumerStats;

public interface RuleEngineStatisticsService {

    void reportQueueStats(long ts, ScRuleEngineConsumerStats stats);
}
