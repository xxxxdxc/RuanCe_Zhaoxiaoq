// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.entity;

import org.springframework.beans.factory.annotation.Autowired;
import com.sconnect.server.cache.VersionedCacheKey;
import com.sconnect.server.cache.VersionedScCache;
import com.sconnect.server.common.data.HasVersion;

import java.io.Serializable;

public abstract class CachedVersionedEntityService<K extends VersionedCacheKey, V extends Serializable & HasVersion, E> extends AbstractCachedEntityService<K, V, E> {

    @Autowired
    protected VersionedScCache<K, V> cache;

}
