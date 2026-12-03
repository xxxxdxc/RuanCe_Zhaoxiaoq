// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql;

import com.google.common.util.concurrent.SettableFuture;
import lombok.Getter;
import lombok.ToString;

@ToString(exclude = "future")
public final class ScSqlQueueElement<E, R> {
    @Getter
    private final SettableFuture<R> future;
    @Getter
    private final E entity;

    public ScSqlQueueElement(SettableFuture<R> future, E entity) {
        this.future = future;
        this.entity = entity;
    }
}


