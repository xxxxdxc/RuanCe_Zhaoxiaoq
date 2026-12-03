// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.integration.api.IntegrationContext;
import com.sconnect.integration.api.util.IntegrationMqttClientSettingsComponent;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.queue.util.ScCoreComponent;

@ScCoreComponent
@RequiredArgsConstructor
@Service
public class ScCoreIntegrationContextProvider implements IntegrationContextProvider {

    private final IntegrationContextComponent contextComponent;
    private final IntegrationMqttClientSettingsComponent integrationMqttClientSettingsComponent;

    @Override
    public IntegrationContext buildIntegrationContext(Integration configuration) {
        return new LocalIntegrationContext(contextComponent, configuration, integrationMqttClientSettingsComponent);
    }

}
