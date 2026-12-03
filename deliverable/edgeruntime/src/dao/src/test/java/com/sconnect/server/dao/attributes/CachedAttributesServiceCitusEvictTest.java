// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.attributes;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.MoreExecutors;
import org.junit.Before;
import org.junit.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.sconnect.server.cache.VersionedScCache;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.util.ScPair;
import com.sconnect.server.common.msg.edgequery.EdgeQueryService;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.dao.sql.citus.CitusSettings;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class CachedAttributesServiceCitusEvictTest {

    private final TenantId tenantId = TenantId.SYS_TENANT_ID;
    private final EntityId entityId = new DeviceId(UUID.randomUUID());
    private final AttributeScope scope = AttributeScope.SERVER_SCOPE;
    private final String key = "temperature";
    private final Long version = 5L;

    @SuppressWarnings("unchecked")
    private final VersionedScCache<AttributeCacheKey, AttributeKvEntry> cache = mock(VersionedScCache.class);
    private AttributesDao attributesDao;
    private EdgeQueryService edgequeryService;

    @Before
    public void setUp() {
        attributesDao = mock(AttributesDao.class);
        edgequeryService = mock(EdgeQueryService.class);
        when(attributesDao.removeAllWithVersions(tenantId, entityId, scope, List.of(key)))
                .thenReturn(List.of(Futures.immediateFuture(ScPair.of(key, version))));
    }

    private CachedAttributesService service(CitusSettings citusSettings) {
        CachedAttributesService service = new CachedAttributesService(attributesDao, null, edgequeryService,
                mock(StatsFactory.class), null, cache, citusSettings);
        ReflectionTestUtils.setField(service, "cacheExecutor", MoreExecutors.newDirectExecutorService());
        return service;
    }

    @Test
    public void givenCitusEnabled_whenRemoveAll_thenUnversionedEvict() throws Exception {
        CitusSettings citusSettings = mock(CitusSettings.class);
        when(citusSettings.isEnabled()).thenReturn(true);

        service(citusSettings).removeAll(tenantId, entityId, scope, List.of(key)).get();

        AttributeCacheKey cacheKey = new AttributeCacheKey(scope, entityId, key);
        verify(cache, times(1)).evict(cacheKey);
        verify(cache, never()).evict(eq(cacheKey), anyLong());
    }

    @Test
    public void givenCitusDisabled_whenRemoveAll_thenVersionedEvict() throws Exception {
        CitusSettings citusSettings = mock(CitusSettings.class);
        when(citusSettings.isEnabled()).thenReturn(false);

        service(citusSettings).removeAll(tenantId, entityId, scope, List.of(key)).get();

        AttributeCacheKey cacheKey = new AttributeCacheKey(scope, entityId, key);
        verify(cache, times(1)).evict(cacheKey, version);
        verify(cache, never()).evict(cacheKey);
    }

}
