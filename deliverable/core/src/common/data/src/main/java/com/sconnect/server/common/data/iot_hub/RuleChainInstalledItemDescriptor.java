// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.iot_hub;

import lombok.Data;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.RuleChainId;

@Data
public class RuleChainInstalledItemDescriptor implements IotHubInstalledItemDescriptor {

    private RuleChainId ruleChainId;
    private EntityId targetProfileId;

}
