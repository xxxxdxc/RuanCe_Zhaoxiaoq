// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.integration;

import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;

import java.util.UUID;

@Data
public class ScIntegrationDownlinkConfiguration implements NodeConfiguration<ScIntegrationDownlinkConfiguration> {

    private UUID integrationId;

    @Override
    public ScIntegrationDownlinkConfiguration defaultConfiguration() {
        ScIntegrationDownlinkConfiguration configuration = new ScIntegrationDownlinkConfiguration();
        configuration.setIntegrationId(null);
        return configuration;
    }
}
