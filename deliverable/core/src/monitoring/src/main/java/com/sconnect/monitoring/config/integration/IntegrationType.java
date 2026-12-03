// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.monitoring.config.integration;

import lombok.AllArgsConstructor;
import lombok.Getter;
import com.sconnect.monitoring.service.integration.IntegrationHealthChecker;
import com.sconnect.monitoring.service.integration.impl.CoapIntegrationHealthChecker;
import com.sconnect.monitoring.service.integration.impl.HttpIntegrationHealthChecker;
import com.sconnect.monitoring.service.integration.impl.MqttIntegrationHealthChecker;

@AllArgsConstructor
@Getter
public enum IntegrationType {

    HTTP("HTTP", HttpIntegrationHealthChecker.class),
    COAP("CoAP", CoapIntegrationHealthChecker.class),
    MQTT("MQTT", MqttIntegrationHealthChecker.class);

    private final String name;
    private final Class<? extends IntegrationHealthChecker<?>> serviceClass;

}
