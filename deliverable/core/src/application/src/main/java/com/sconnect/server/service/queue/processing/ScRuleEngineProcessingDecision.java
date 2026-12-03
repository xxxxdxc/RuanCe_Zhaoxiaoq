// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.queue.processing;

import lombok.Data;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

import java.util.UUID;
import java.util.concurrent.ConcurrentMap;

@Data
public class ScRuleEngineProcessingDecision {

    private final boolean commit;
    private final ConcurrentMap<UUID, ScProtoQueueMsg<ToRuleEngineMsg>> reprocessMap;

}
