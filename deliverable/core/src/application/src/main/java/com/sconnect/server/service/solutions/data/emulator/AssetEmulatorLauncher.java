// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.solutions.data.emulator;

import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.queue.discovery.PartitionService;
import com.sconnect.server.queue.discovery.ScServiceInfoProvider;
import com.sconnect.server.queue.provider.ScQueueProducerProvider;
import com.sconnect.server.service.solutions.data.definition.EmulatorDefinition;
import com.sconnect.server.service.telemetry.TelemetrySubscriptionService;

import java.util.concurrent.ExecutorService;

@Slf4j
public class AssetEmulatorLauncher extends AbstractEmulatorLauncher<Asset> {

    @Builder
    public AssetEmulatorLauncher(Asset entity, EmulatorDefinition emulatorDefinition, ExecutorService oldTelemetryExecutor, ScClusterService scClusterService,
                                 PartitionService partitionService,
                                 ScQueueProducerProvider scQueueProducerProvider,
                                 ScServiceInfoProvider serviceInfoProvider,
                                 TelemetrySubscriptionService tsSubService) throws Exception {
        super(entity, emulatorDefinition, oldTelemetryExecutor, scClusterService, partitionService, scQueueProducerProvider, serviceInfoProvider, tsSubService);
    }

}
