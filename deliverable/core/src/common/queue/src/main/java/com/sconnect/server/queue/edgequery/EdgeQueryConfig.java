// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.edgequery;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@Data
public class EdgeQueryConfig {

    @Value("${queue.edgeQuery.partitions:12}")
    private int partitions;
    @Value("${service.edgeQuery.label:}")
    private String label;
    @Value("#{'${queue.edgeQuery.partitioning_strategy:tenant}'.toUpperCase()}")
    private EdgeQueryPartitioningStrategy partitioningStrategy;

    @Value("${queue.edgeQuery.events_topic:edgeQuery.events}")
    private String eventsTopic;
    @Value("${queue.edgeQuery.state_topic:edgeQuery.state}")
    private String stateTopic;
    @Value("${queue.edgeQuery.requests_topic:edgeQuery.requests}")
    private String requestsTopic;
    @Value("${queue.edgeQuery.responses_topic:edgeQuery.responses}")
    private String responsesTopic;
    @Value("${queue.edgeQuery.poll_interval:25}")
    private long pollInterval;
    @Value("${queue.edgeQuery.max_pending_requests:10000}")
    private int maxPendingRequests;
    @Value("${queue.edgeQuery.max_request_timeout:20000}")
    private int maxRequestTimeout;
    @Value("${queue.edgeQuery.request_executor_size:50}")
    private int requestExecutorSize;
    @Value("${queue.edgeQuery.versions_cache_ttl:60}")
    private int versionsCacheTtl;

    public String getLabel() {
        if (partitioningStrategy == EdgeQueryPartitioningStrategy.NONE) {
            label = "all"; // single set for all instances, so that each instance has all partitions
        }
        return label;
    }

    public enum EdgeQueryPartitioningStrategy {
        TENANT, NONE
    }

}
