// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.ruleengine;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.gen.transport.TransportProtos;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Created by ashvayka on 16.04.18.
 */
public interface RuleEngineCallService {

    void processRestApiCallToRuleEngine(TenantId tenantId, UUID requestId, ScMsg request, boolean useQueueFromScMsg, Consumer<ScMsg> responseConsumer);

    void onQueueMsg(TransportProtos.RestApiCallResponseMsgProto restApiCallResponseMsg, ScCallback callback);
}
