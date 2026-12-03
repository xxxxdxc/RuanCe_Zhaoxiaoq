// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.queue.provider;

import com.sconnect.server.gen.transport.TransportProtos.ToScReportNotificationMsg;
import com.sconnect.server.queue.ScQueueConsumer;
import com.sconnect.server.queue.common.ScProtoQueueMsg;

public interface ScReportQueueFactory {

    ScQueueConsumer<ScProtoQueueMsg<ToScReportNotificationMsg>> createScReportNotificationsConsumer();

}
