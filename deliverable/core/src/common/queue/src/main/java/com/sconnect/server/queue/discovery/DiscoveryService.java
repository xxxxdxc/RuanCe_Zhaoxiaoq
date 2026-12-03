// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.discovery;

import com.sconnect.server.gen.transport.TransportProtos;

import java.util.List;

public interface DiscoveryService {

    List<TransportProtos.ServiceInfo> getOtherServers();

    boolean isMonolith();

    void setReady(boolean ready);

}
