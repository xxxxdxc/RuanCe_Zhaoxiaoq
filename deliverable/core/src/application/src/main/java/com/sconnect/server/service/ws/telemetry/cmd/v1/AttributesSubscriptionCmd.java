// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.ws.telemetry.cmd.v1;

import lombok.NoArgsConstructor;
import com.sconnect.server.service.ws.WsCmdType;

/**
 * @author Andrew Shvayka
 */
@NoArgsConstructor
public class AttributesSubscriptionCmd extends SubscriptionCmd {

    @Override
    public WsCmdType getType() {
        return WsCmdType.ATTRIBUTES;
    }

}
