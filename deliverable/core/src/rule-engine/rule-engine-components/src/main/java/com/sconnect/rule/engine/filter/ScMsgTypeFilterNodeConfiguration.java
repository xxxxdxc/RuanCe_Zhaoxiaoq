// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

import java.util.Arrays;
import java.util.List;

import static com.sconnect.server.common.data.msg.ScMsgType.POST_ATTRIBUTES_REQUEST;
import static com.sconnect.server.common.data.msg.ScMsgType.POST_TELEMETRY_REQUEST;
import static com.sconnect.server.common.data.msg.ScMsgType.TO_SERVER_RPC_REQUEST;

/**
 * Created by ashvayka on 19.01.18.
 */
@Data
public class ScMsgTypeFilterNodeConfiguration implements NodeConfiguration<ScMsgTypeFilterNodeConfiguration> {

    private List<String> messageTypes;

    @Override
    public ScMsgTypeFilterNodeConfiguration defaultConfiguration() {
        var configuration = new ScMsgTypeFilterNodeConfiguration();
        configuration.setMessageTypes(Arrays.asList(
                POST_ATTRIBUTES_REQUEST.name(),
                POST_TELEMETRY_REQUEST.name(),
                TO_SERVER_RPC_REQUEST.name()));
        return configuration;
    }
}
