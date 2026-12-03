// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.integration.api.SconnectPlatformIntegration;
import com.sconnect.server.common.data.integration.Integration;
import com.sconnect.server.common.data.integration.IntegrationType;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.gen.integration.IntegrationValidationRequestProto;
import com.sconnect.server.gen.transport.TransportProtos.IntegrationDownlinkMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.IntegrationValidationResponseProto;

import java.util.Set;

public interface IntegrationManagerService {

    ListenableFuture<Void> validateIntegrationConfiguration(Integration integration);

    ListenableFuture<Void> checkIntegrationConnection(Integration integration);

    ListenableFuture<SconnectPlatformIntegration> getIntegrationByRoutingKey(String key);

    void refresh(IntegrationType integrationType, Set<TopicPartitionInfo> newPartitions);

    void handleComponentLifecycleMsg(ComponentLifecycleMsg componentLifecycleMsg);

    void handleDownlink(IntegrationDownlinkMsgProto downlinkMsg, ScCallback callback);

    void handleValidationRequest(IntegrationValidationRequestProto validationRequestMsg, ScCallback callback);

    void handleValidationResponse(IntegrationValidationResponseProto validationRequestMsg, ScCallback callback);

    int getIntegrationConnectionCheckApiRequestTimeoutSec();

}
