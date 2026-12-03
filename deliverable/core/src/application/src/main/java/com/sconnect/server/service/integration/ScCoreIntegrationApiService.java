// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.gen.integration.IntegrationApiRequestMsg;
import com.sconnect.server.gen.integration.IntegrationApiResponseMsg;
import com.sconnect.server.gen.integration.ToCoreIntegrationMsg;
import com.sconnect.server.queue.ScQueueHandler;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

import java.util.Collection;

public interface ScCoreIntegrationApiService extends ScQueueHandler<ScProtoQueueMsg<IntegrationApiRequestMsg>, ScProtoQueueMsg<IntegrationApiResponseMsg>> {

    void handle(Collection<ScProtoQueueMsg<ToCoreIntegrationMsg>> msg, ScCallback callback);

}
