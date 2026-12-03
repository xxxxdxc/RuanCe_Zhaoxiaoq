// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.eventsourcing;

public class StopCloudEventProcessingEvent {

    public static final StopCloudEventProcessingEvent INSTANCE = new StopCloudEventProcessingEvent();

    private StopCloudEventProcessingEvent() {}
}
