// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.event.runner;

public interface CloudEventUplinkProcessingRunner {

    void init();
    void shutdown();
}
