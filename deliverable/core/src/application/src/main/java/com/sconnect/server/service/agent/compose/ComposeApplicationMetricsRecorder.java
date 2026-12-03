// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.agent.compose;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.id.AgentApplicationId;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.BasicTsKvEntry;
import com.sconnect.server.common.data.kv.DoubleDataEntry;
import com.sconnect.server.common.data.kv.LongDataEntry;
import com.sconnect.server.common.data.kv.TsKvEntry;
import com.sconnect.server.gen.agent.v1.ApplicationMetrics;
import com.sconnect.server.service.agent.AgentMetricsTimeseriesService;

import java.util.ArrayList;
import java.util.List;

import static com.sconnect.server.service.agent.AgentMetricsKeys.CPU_PERCENT;
import static com.sconnect.server.service.agent.AgentMetricsKeys.MEMORY_BYTES;
import static com.sconnect.server.service.agent.AgentMetricsKeys.VOLUME_BYTES;

@Service
@ScCoreComponent
@Slf4j
@RequiredArgsConstructor
public class ComposeApplicationMetricsRecorder {

    private final AgentMetricsTimeseriesService metricsTsService;

    public void record(TenantId tenantId, AgentApplicationId appId, ApplicationMetrics metrics) {
        long ts = System.currentTimeMillis();
        List<TsKvEntry> kvEntries = new ArrayList<>(3);
        kvEntries.add(new BasicTsKvEntry(ts, new DoubleDataEntry(CPU_PERCENT, metrics.getCpuPercent())));
        kvEntries.add(new BasicTsKvEntry(ts, new LongDataEntry(MEMORY_BYTES, metrics.getMemoryBytes())));
        if (metrics.hasVolumeBytes()) {
            kvEntries.add(new BasicTsKvEntry(ts, new LongDataEntry(VOLUME_BYTES, metrics.getVolumeBytes())));
        }
        metricsTsService.save(tenantId, appId, kvEntries, "app " + appId);
    }
}
