// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.kafka.basic;

import lombok.AllArgsConstructor;
import lombok.Data;
import com.sconnect.integration.kafka.KafkaIntegrationMsg;

@Data
@AllArgsConstructor
public class BasicKafkaIntegrationMsg implements KafkaIntegrationMsg {

    private final String msg;
}
