// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.edge;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.server.common.data.AttributeScope;

@EqualsAndHashCode(callSuper = true)
@Data
public class ScMsgPushToCloudNodeConfiguration extends BaseScMsgPushNodeConfiguration {

    @Override
    public ScMsgPushToCloudNodeConfiguration defaultConfiguration() {
        ScMsgPushToCloudNodeConfiguration configuration = new ScMsgPushToCloudNodeConfiguration();
        configuration.setScope(AttributeScope.SERVER_SCOPE.name());
        return configuration;
    }

}
