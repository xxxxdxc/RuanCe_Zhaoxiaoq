// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.transform;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.id.EntityGroupId;

@Data
public class ScDuplicateMsgToGroupNodeConfiguration implements NodeConfiguration<ScDuplicateMsgToGroupNodeConfiguration> {

    private EntityGroupId entityGroupId;

    private boolean entityGroupIsMessageOriginator;

    @Override
    public ScDuplicateMsgToGroupNodeConfiguration defaultConfiguration() {
        var configuration = new ScDuplicateMsgToGroupNodeConfiguration();
        configuration.setEntityGroupIsMessageOriginator(true);
        return configuration;
    }
}
