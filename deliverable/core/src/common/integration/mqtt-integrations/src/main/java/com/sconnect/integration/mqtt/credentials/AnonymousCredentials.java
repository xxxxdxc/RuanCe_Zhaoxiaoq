// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.mqtt.credentials;

import io.netty.handler.ssl.SslContext;
import com.sconnect.mqtt.MqttClientConfig;

import java.util.Optional;

public class AnonymousCredentials implements MqttClientCredentials {

    @Override
    public Optional<SslContext> initSslContext() {
        return Optional.empty();
    }

    @Override
    public void configure(MqttClientConfig config) {

    }
}
