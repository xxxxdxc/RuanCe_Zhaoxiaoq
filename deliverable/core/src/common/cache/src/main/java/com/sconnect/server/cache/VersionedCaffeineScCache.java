// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache;

import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import com.sconnect.server.common.data.HasVersion;
import com.sconnect.server.common.data.util.ScPair;

import java.io.Serializable;

public abstract class VersionedCaffeineScCache<K extends VersionedCacheKey, V extends Serializable & HasVersion> extends CaffeineScTransactionalCache<K, V> implements VersionedScCache<K, V> {

    public VersionedCaffeineScCache(CacheManager cacheManager, String cacheName) {
        super(cacheManager, cacheName);
    }

    @Override
    public ScCacheValueWrapper<V> get(K key) {
        ScPair<Long, V> versionValuePair = doGet(key);
        if (versionValuePair != null) {
            return SimpleScCacheValueWrapper.wrap(versionValuePair.getSecond());
        }
        return null;
    }

    @Override
    public void put(K key, V value) {
        Long version = getVersion(value);
        if (version == null) {
            return;
        }
        doPut(key, value, version);
    }

    private void doPut(K key, V value, Long version) {
        lock.lock();
        try {
            ScPair<Long, V> versionValuePair = doGet(key);
            if (versionValuePair == null || version > versionValuePair.getFirst()) {
                failAllTransactionsByKey(key);
                cache.put(key, wrapValue(value, version));
            }
        } finally {
            lock.unlock();
        }
    }

    private ScPair<Long, V> doGet(K key) {
        Cache.ValueWrapper source = cache.get(key);
        return source == null ? null : (ScPair<Long, V>) source.get();
    }

    @Override
    public void evict(K key) {
        lock.lock();
        try {
            failAllTransactionsByKey(key);
            cache.evict(key);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void evict(K key, Long version) {
        if (version == null) {
            return;
        }
        doPut(key, null, version);
    }

    @Override
    void doPutIfAbsent(K key, V value) {
        cache.putIfAbsent(key, wrapValue(value, getVersion(value)));
    }

    private ScPair<Long, V> wrapValue(V value, Long version) {
        return ScPair.of(version, value);
    }

}
