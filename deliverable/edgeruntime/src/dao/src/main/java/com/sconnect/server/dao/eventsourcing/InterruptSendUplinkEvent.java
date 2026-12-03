// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.eventsourcing;

public class InterruptSendUplinkEvent {

    public static final InterruptSendUplinkEvent INSTANCE = new InterruptSendUplinkEvent();

    private InterruptSendUplinkEvent() {}
}
