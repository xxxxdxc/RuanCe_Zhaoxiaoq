// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.snmp.event;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.sconnect.server.queue.discovery.ScApplicationEventListener;
import com.sconnect.server.queue.discovery.event.ServiceListChangedEvent;
import com.sconnect.server.queue.util.ScSnmpTransportComponent;
import com.sconnect.server.transport.snmp.service.SnmpTransportBalancingService;

@ScSnmpTransportComponent
@Component
@RequiredArgsConstructor
public class ServiceListChangedEventListener extends ScApplicationEventListener<ServiceListChangedEvent> {
    private final SnmpTransportBalancingService snmpTransportBalancingService;

    @Override
    protected void onScApplicationEvent(ServiceListChangedEvent event) {
        snmpTransportBalancingService.onServiceListChanged(event);
    }
}
