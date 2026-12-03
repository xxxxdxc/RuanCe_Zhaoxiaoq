// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.nosql;

import com.google.common.base.Function;
import com.google.common.util.concurrent.AsyncFunction;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import jakarta.annotation.Nullable;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import com.sconnect.common.util.SconnectExecutors;

import java.util.concurrent.ExecutorService;

/**
 * Created by ashvayka on 21.02.17.
 */
public abstract class CassandraAbstractAsyncDao extends CassandraAbstractDao {

    protected ExecutorService readResultsProcessingExecutor;

    @Value("${cassandra.query.result_processing_threads:50}")
    private int threadPoolSize;

    @Value("${cassandra.query.max_result_set_size_in_bytes:52428800}")
    protected long maxResultSetSizeBytes;

    @PostConstruct
    public void startExecutor() {
        readResultsProcessingExecutor = SconnectExecutors.newWorkStealingPool(threadPoolSize, "cassandra-callback");
    }

    @PreDestroy
    public void stopExecutor() {
        if (readResultsProcessingExecutor != null) {
            readResultsProcessingExecutor.shutdownNow();
        }
    }

    protected <T> ListenableFuture<T> getFuture(ScResultSetFuture future, java.util.function.Function<ScResultSet, T> transformer) {
        return Futures.transform(future, new Function<ScResultSet, T>() {
            @Nullable
            @Override
            public T apply(@Nullable ScResultSet input) {
                return transformer.apply(input);
            }
        }, readResultsProcessingExecutor);
    }

    protected <T> ListenableFuture<T> getFutureAsync(ScResultSetFuture future, com.google.common.util.concurrent.AsyncFunction<ScResultSet, T> transformer) {
        return Futures.transformAsync(future, new AsyncFunction<ScResultSet, T>() {
            @Nullable
            @Override
            public ListenableFuture<T> apply(@Nullable ScResultSet input) {
                try {
                    return transformer.apply(input);
                } catch (Exception e) {
                    return Futures.immediateFailedFuture(e);
                }
            }
        }, readResultsProcessingExecutor);
    }

}
