// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.context;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.integration.api.IntegrationContext;
import com.sconnect.integration.api.IntegrationStatisticsService;
import com.sconnect.integration.api.util.IntegrationMqttClientSettingsComponent;
import com.sconnect.integration.api.util.LogSettingsComponent;
import com.sconnect.integration.service.api.IntegrationApiService;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.util.ScIntegrationExecutorComponent;
import com.sconnect.server.service.integration.EventStorageService;
import com.sconnect.server.service.integration.IntegrationContextProvider;

@ScIntegrationExecutorComponent
@Service
@RequiredArgsConstructor
public class ScIntegrationExecutorContextProvider implements IntegrationContextProvider {

    private final ScServiceInfoProvider serviceInfoProvider;
    private final IntegrationApiService apiService;
    private final IntegrationStatisticsService statisticsService;
    private final ScIntegrationExecutorContextComponent contextComponent;
    private final LogSettingsComponent logSettingsComponent;
    private final IntegrationMqttClientSettingsComponent integrationMqttClientSettingsComponent;
    private final EventStorageService eventStorageService;

    @Override
    public IntegrationContext buildIntegrationContext(Integration configuration) {
        return new ScIntegrationExecutorIntegrationContext(
                serviceInfoProvider.getServiceId(), apiService, statisticsService,
                contextComponent, logSettingsComponent, integrationMqttClientSettingsComponent, configuration, eventStorageService
        );
    }

}
