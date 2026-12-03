// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.rule.engine.util.ScMsgSource;

@Data
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ScFetchDeviceCredentialsNodeConfiguration extends ScAbstractFetchToNodeConfiguration implements NodeConfiguration<ScFetchDeviceCredentialsNodeConfiguration> {

    @Override
    public ScFetchDeviceCredentialsNodeConfiguration defaultConfiguration() {
        var configuration = new ScFetchDeviceCredentialsNodeConfiguration();
        configuration.setFetchTo(ScMsgSource.METADATA);
        return configuration;
    }

}
