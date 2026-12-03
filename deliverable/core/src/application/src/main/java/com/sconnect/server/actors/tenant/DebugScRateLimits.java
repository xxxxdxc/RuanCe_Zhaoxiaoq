// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.tenant;

import lombok.AllArgsConstructor;
import lombok.Data;
import com.sconnect.server.common.msg.tools.ScRateLimits;

@Data
@AllArgsConstructor
public class DebugScRateLimits {

    private ScRateLimits scRateLimits;
    private boolean ruleChainEventSaved;

}
