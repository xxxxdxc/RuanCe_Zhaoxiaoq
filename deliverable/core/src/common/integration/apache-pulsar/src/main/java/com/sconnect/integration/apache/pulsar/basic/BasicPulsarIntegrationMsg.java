// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.apache.pulsar.basic;

import lombok.AllArgsConstructor;
import lombok.Data;
import com.sconnect.integration.apache.pulsar.PulsarIntegrationMsg;

@Data
@AllArgsConstructor
public class BasicPulsarIntegrationMsg implements PulsarIntegrationMsg {

    private final byte[] msg;
}
