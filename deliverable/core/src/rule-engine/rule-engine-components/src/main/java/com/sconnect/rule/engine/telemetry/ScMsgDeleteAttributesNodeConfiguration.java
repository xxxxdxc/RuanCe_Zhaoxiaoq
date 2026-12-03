// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.telemetry;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.DataConstants;

import java.util.Collections;
import java.util.List;

@Data
public class ScMsgDeleteAttributesNodeConfiguration implements NodeConfiguration<ScMsgDeleteAttributesNodeConfiguration> {

    private String scope;
    private List<String> keys;
    private boolean sendAttributesDeletedNotification;
    private boolean notifyDevice;

    @Override
    public ScMsgDeleteAttributesNodeConfiguration defaultConfiguration() {
        ScMsgDeleteAttributesNodeConfiguration configuration = new ScMsgDeleteAttributesNodeConfiguration();
        configuration.setScope(DataConstants.SERVER_SCOPE);
        configuration.setKeys(Collections.emptyList());
        configuration.setSendAttributesDeletedNotification(false);
        configuration.setNotifyDevice(false);
        return configuration;
    }
}
