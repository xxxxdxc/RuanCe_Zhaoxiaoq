// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.mqtt;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.integration.api.data.ContentType;

public interface MqttIntegrationMsg {

    String getTopic();

    JsonNode toJson();

    ContentType getContentType();
}
