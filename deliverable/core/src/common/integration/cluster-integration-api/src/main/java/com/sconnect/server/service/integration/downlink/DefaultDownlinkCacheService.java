// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration.downlink;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.integration.api.data.DownLinkMsg;
import com.sconnect.integration.api.data.IntegrationDownlinkMsg;
import com.sconnect.server.cache.ScTransactionalCache;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IntegrationId;

import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Created by ashvayka on 22.02.18.
 */
@RequiredArgsConstructor
@Service
@Slf4j
public class DefaultDownlinkCacheService implements DownlinkCacheService {

    private final ScTransactionalCache<DownlinkCacheKey, DownLinkMsg> cache;

    @Override
    public DownLinkMsg get(IntegrationId integrationId, EntityId entityId) {
        return cache.getAndPutInTransaction(new DownlinkCacheKey(integrationId, entityId), () -> null, true);
    }

    @Override
    public DownLinkMsg put(IntegrationDownlinkMsg msg) {
        return getAndMerge(msg, DownLinkMsg::from, DownLinkMsg::merge);
    }

    @Override
    public void remove(IntegrationId integrationId, EntityId entityId) {
        cache.evict(new DownlinkCacheKey(integrationId, entityId));
    }

    private <T extends IntegrationDownlinkMsg> DownLinkMsg getAndMerge(T msg, Function<T, DownLinkMsg> from, BiFunction<DownLinkMsg, T, DownLinkMsg> merge) {
        var cacheKey = new DownlinkCacheKey(msg.getIntegrationId(), msg.getEntityId());
        var cacheValue = cache.get(cacheKey);

        DownLinkMsg result = cacheValue != null ? cacheValue.get() : null;

        if (result == null) {
            result = from.apply(msg);
        } else {
            result = merge.apply(result, msg);
        }

        cache.put(cacheKey, result);
        return result;
    }
}
