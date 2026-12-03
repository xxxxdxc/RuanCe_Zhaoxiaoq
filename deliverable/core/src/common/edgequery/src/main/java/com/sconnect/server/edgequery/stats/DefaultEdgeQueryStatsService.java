// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.stats;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.ScBytePool;
import com.sconnect.common.util.ScStringPool;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.common.data.query.EntityDataQuery;
import com.sconnect.server.common.stats.EdgeQueryStatsService;
import com.sconnect.server.common.stats.StatsCounter;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.common.stats.StatsTimer;
import com.sconnect.server.edgequery.repo.DefaultEdgeQueryRepository;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Slf4j
@RequiredArgsConstructor
@ConditionalOnExpression("'${queue.edgeQuery.api.supported:true}' == 'true' && '${queue.edgeQuery.stats.enabled:true}' == 'true'")
public class DefaultEdgeQueryStatsService implements EdgeQueryStatsService {

    private final StatsFactory statsFactory;

    @Value("${queue.edgeQuery.stats.slow_query_threshold}")
    private int slowQueryThreshold;

    private final ConcurrentMap<ObjectType, AtomicInteger> objectCounters = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, StatsTimer> timers = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, StatsCounter> counters = new ConcurrentHashMap<>();

    @PostConstruct
    private void init() {
        statsFactory.createGauge("edgeQueryMapGauges", "stringPoolSize", ScStringPool.getPool(), Map::size);
        statsFactory.createGauge("edgeQueryMapGauges", "bytePoolSize", ScBytePool.getPool(), Map::size);
        statsFactory.createGauge("edgeQueryMapGauges", "tenantReposSize", DefaultEdgeQueryRepository.getRepos(), Map::size);
    }

    @Override
    public void reportAdded(ObjectType objectType) {
        getObjectGauge(objectType).incrementAndGet();
    }

    @Override
    public void reportRemoved(ObjectType objectType) {
        getObjectGauge(objectType).decrementAndGet();
    }

    @Override
    public void reportEntityDataQuery(TenantId tenantId, EntityDataQuery query, long timingNanos) {
        checkTiming(tenantId, query, timingNanos);
        getTimer("entityDataQueryTimer").record(timingNanos, TimeUnit.NANOSECONDS);
    }

    @Override
    public void reportEntityCountQuery(TenantId tenantId, EntityCountQuery query, long timingNanos) {
        checkTiming(tenantId, query, timingNanos);
        getTimer("entityCountQueryTimer").record(timingNanos, TimeUnit.NANOSECONDS);
    }

    @Override
    public void reportEdgeQueryDataQuery(TenantId tenantId, EntityDataQuery query, long timingNanos) {
        checkTiming(tenantId, query, timingNanos);
        getTimer("edgeQueryDataQueryTimer").record(timingNanos, TimeUnit.NANOSECONDS);
    }

    @Override
    public void reportEdgeQueryCountQuery(TenantId tenantId, EntityCountQuery query, long timingNanos) {
        checkTiming(tenantId, query, timingNanos);
        getTimer("edgeQueryCountQueryTimer").record(timingNanos, TimeUnit.NANOSECONDS);
    }

    @Override
    public void reportStringCompressed() {
        getCounter("stringsCompressed").increment();
    }

    @Override
    public void reportStringUncompressed() {
        getCounter("stringsUncompressed").increment();
    }

    private void checkTiming(TenantId tenantId, EntityCountQuery query, long timingNanos) {
        double timingMs = timingNanos / 1000_000.0;
        String queryType = query instanceof EntityDataQuery ? "data" : "count";
        if (timingMs < slowQueryThreshold) {
            log.debug("[{}] Executed " + queryType + " query in {} ms: {}", tenantId, timingMs, query);
        } else {
            log.warn("[{}] Executed slow " + queryType + " query in {} ms: {}", tenantId, timingMs, query);
        }
    }

    private StatsTimer getTimer(String name) {
        return timers.computeIfAbsent(name, __ -> statsFactory.createStatsTimer("edgeQueryTimers", name));
    }

    private StatsCounter getCounter(String name) {
        return counters.computeIfAbsent(name, __ -> statsFactory.createStatsCounter("edgeQueryCounters", name));
    }

    private AtomicInteger getObjectGauge(ObjectType objectType) {
        return objectCounters.computeIfAbsent(objectType, type ->
                statsFactory.createGauge("edgeQueryGauges", "objectsCount", new AtomicInteger(), "objectType", type.name()));
    }

}
