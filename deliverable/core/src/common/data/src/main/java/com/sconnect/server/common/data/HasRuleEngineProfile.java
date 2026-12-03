// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data;

import com.sconnect.server.common.data.id.RuleChainId;

public interface HasRuleEngineProfile {

    RuleChainId getDefaultRuleChainId();

    String getDefaultQueueName();

}
