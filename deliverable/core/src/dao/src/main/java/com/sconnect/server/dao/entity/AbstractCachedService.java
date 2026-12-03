// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.entity;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.sconnect.server.cache.ScTransactionalCache;

import java.io.Serializable;

public abstract class AbstractCachedService<K extends Serializable, V extends Serializable, E> {

    @Autowired
    protected ScTransactionalCache<K, V> cache;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    protected void publishEvictEvent(E event) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            eventPublisher.publishEvent(event);
        } else {
            handleEvictEvent(event);
        }
    }

    public abstract void handleEvictEvent(E event);

}
