// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.edge;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.AttributeScope;

@Data
public class BaseScMsgPushNodeConfiguration implements NodeConfiguration<BaseScMsgPushNodeConfiguration> {

    private String scope;

    @Override
    public BaseScMsgPushNodeConfiguration defaultConfiguration() {
        BaseScMsgPushNodeConfiguration configuration = new BaseScMsgPushNodeConfiguration();
        configuration.setScope(AttributeScope.SERVER_SCOPE.name());
        return configuration;
    }

}
