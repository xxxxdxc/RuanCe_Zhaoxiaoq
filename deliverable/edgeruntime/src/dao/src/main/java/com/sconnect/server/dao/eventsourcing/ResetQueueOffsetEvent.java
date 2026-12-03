// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.eventsourcing;

public class ResetQueueOffsetEvent {

    public static final ResetQueueOffsetEvent INSTANCE = new ResetQueueOffsetEvent();

    private ResetQueueOffsetEvent() {}
}
