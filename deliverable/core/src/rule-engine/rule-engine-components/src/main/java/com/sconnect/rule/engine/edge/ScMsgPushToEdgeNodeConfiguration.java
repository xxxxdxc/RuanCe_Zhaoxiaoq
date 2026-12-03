// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.edge;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.server.common.data.AttributeScope;

@EqualsAndHashCode(callSuper = true)
@Data
public class ScMsgPushToEdgeNodeConfiguration extends BaseScMsgPushNodeConfiguration {

    @Override
    public ScMsgPushToEdgeNodeConfiguration defaultConfiguration() {
        ScMsgPushToEdgeNodeConfiguration configuration = new ScMsgPushToEdgeNodeConfiguration();
        configuration.setScope(AttributeScope.SERVER_SCOPE.name());
        return configuration;
    }

}
