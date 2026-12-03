// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration.state;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import com.sconnect.integration.api.SconnectPlatformIntegration;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Data
@RequiredArgsConstructor
public class IntegrationState {

    private final Lock updateLock = new ReentrantLock();
    private final Queue<ComponentLifecycleEvent> updateQueue = new ConcurrentLinkedQueue<>();
    private final TenantId tenantId;
    private final IntegrationId id;

    private volatile ComponentLifecycleEvent currentState;
    private volatile SconnectPlatformIntegration<?> integration;
    private Integration configuration;

}
