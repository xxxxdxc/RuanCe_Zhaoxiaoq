// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.snmp.event;

import com.sconnect.server.queue.discovery.event.ScApplicationEvent;

public class SnmpTransportListChangedEvent extends ScApplicationEvent {
    public SnmpTransportListChangedEvent() {
        super(new Object());
    }
}
