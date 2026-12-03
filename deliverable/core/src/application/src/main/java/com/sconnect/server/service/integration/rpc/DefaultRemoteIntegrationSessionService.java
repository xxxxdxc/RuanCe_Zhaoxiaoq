// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration.rpc;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.ScTransactionalCache;
import com.sconnect.server.common.data.id.IntegrationId;

@RequiredArgsConstructor
@Service
public class DefaultRemoteIntegrationSessionService implements RemoteIntegrationSessionService {

    private final ScTransactionalCache<IntegrationId, IntegrationSession> cache;

    @Override
    public IntegrationSession findIntegrationSession(IntegrationId integrationId) {
        return cache.getAndPutInTransaction(integrationId, () -> null, true);
    }

    @Override
    public IntegrationSession putIntegrationSession(IntegrationId integrationId, IntegrationSession session) {
        cache.put(integrationId, session);
        return session;
    }

    @Override
    public void removeIntegrationSession(IntegrationId integrationId) {
        cache.evict(integrationId);
    }
}
