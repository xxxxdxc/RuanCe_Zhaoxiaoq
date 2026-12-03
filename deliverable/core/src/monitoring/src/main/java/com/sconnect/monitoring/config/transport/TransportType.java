// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.monitoring.config.transport;

import lombok.AllArgsConstructor;
import lombok.Getter;
import com.sconnect.monitoring.service.transport.TransportHealthChecker;
import com.sconnect.monitoring.service.transport.impl.CoapTransportHealthChecker;
import com.sconnect.monitoring.service.transport.impl.HttpTransportHealthChecker;
import com.sconnect.monitoring.service.transport.impl.Lwm2mTransportHealthChecker;
import com.sconnect.monitoring.service.transport.impl.MqttTransportHealthChecker;

@AllArgsConstructor
@Getter
public enum TransportType {

    MQTT("MQTT", MqttTransportHealthChecker.class),
    COAP("CoAP",CoapTransportHealthChecker.class),
    HTTP("HTTP", HttpTransportHealthChecker.class),
    LWM2M("LwM2M", Lwm2mTransportHealthChecker.class);

    private final String name;
    private final Class<? extends TransportHealthChecker<?>> serviceClass;

}
