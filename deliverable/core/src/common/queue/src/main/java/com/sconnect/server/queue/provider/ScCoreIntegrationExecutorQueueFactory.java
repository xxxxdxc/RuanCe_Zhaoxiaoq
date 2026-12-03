// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.queue.provider;

import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.gen.integration.ToIntegrationExecutorDownlinkMsg;
import com.sconnect.server.gen.integration.ToIntegrationExecutorNotificationMsg;
import com.sconnect.server.gen.js.JsInvokeProtos;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.ScQueueRequestTemplate;
import com.sconnect.server.queue.common.ScProtoJsQueueMsg;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

/**
 * Shared Producers and Consumers used by both SConnect Core and Integration Executor
 */
public interface ScCoreIntegrationExecutorQueueFactory extends ScUsageStatsClientQueueFactory {

    /**
     * Used to consume high priority messages by SConnect Integration Executor
     *
     * @return
     */
    ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorNotificationMsg>> createToIntegrationExecutorNotificationsMsgConsumer();

    /**
     * Used to consume high priority messages by SConnect Integration Executor
     *
     * @return
     * @param integrationType
     */
    ScQueueConsumer<ScProtoQueueMsg<ToIntegrationExecutorDownlinkMsg>> createToIntegrationExecutorDownlinkMsgConsumer(IntegrationType integrationType);

    ScQueueRequestTemplate<ScProtoJsQueueMsg<JsInvokeProtos.RemoteJsRequest>, ScProtoQueueMsg<JsInvokeProtos.RemoteJsResponse>> createRemoteJsRequestTemplate();

}
