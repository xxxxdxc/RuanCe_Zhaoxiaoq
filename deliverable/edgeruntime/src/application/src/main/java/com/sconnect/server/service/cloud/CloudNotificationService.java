// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud;

import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.gen.transport.TransportProtos;

public interface CloudNotificationService {

    void pushNotificationToCloud(TransportProtos.CloudNotificationMsgProto cloudNotificationMsg, ScCallback callback);

}
