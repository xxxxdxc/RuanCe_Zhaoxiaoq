// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql;

import com.google.common.util.concurrent.ListenableFuture;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

public interface ScSqlQueue<E, R> {

    void init(ScheduledLogExecutorComponent logExecutor, Function<List<E>, List<R>> saveFunction, Comparator<E> batchUpdateComparator, Function<List<ScSqlQueueElement<E, R>>, List<ScSqlQueueElement<E, R>>> filter, int queueIndex);

    void destroy();

    ListenableFuture<R> add(E element);
}
