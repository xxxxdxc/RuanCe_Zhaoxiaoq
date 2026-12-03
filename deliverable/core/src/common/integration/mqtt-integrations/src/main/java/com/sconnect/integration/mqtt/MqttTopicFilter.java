// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.mqtt;

import lombok.Data;

@Data
public class MqttTopicFilter {

    private String filter;
    private int qos;

}
