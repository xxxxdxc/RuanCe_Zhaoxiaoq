// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.event.sender;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.cloud.CloudEvent;

import java.util.List;

public interface CloudEventUplinkSender {

    ListenableFuture<Boolean> sendCloudEvents(List<CloudEvent> cloudEvents, boolean isGeneralMsg);
    void init();
    void shutdown();
}
