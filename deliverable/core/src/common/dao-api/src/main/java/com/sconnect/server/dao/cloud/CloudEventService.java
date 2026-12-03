// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.cloud;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.TimePageLink;

import java.util.concurrent.ExecutionException;

/**
 * Stores the events an Edge instance reports to the cloud and reads them back.
 */
public interface CloudEventService {

    void saveCloudEvent(TenantId tenantId,
                        CloudEventType cloudEventType,
                        EdgeEventActionType cloudEventAction,
                        EntityId entityId,
                        JsonNode entityBody,
                        EntityGroupId entityGroupId) throws ExecutionException, InterruptedException;

    ListenableFuture<Void> saveCloudEventAsync(TenantId tenantId,
                                               CloudEventType cloudEventType,
                                               EdgeEventActionType cloudEventAction,
                                               EntityId entityId,
                                               JsonNode entityBody,
                                               EntityGroupId entityGroupId);

    ListenableFuture<Void> saveAsync(CloudEvent cloudEvent);

    ListenableFuture<Void> saveTsKvAsync(CloudEvent cloudEvent);

    PageData<CloudEvent> findCloudEvents(TenantId tenantId, Long seqIdStart, Long seqIdEnd, TimePageLink pageLink);

    PageData<CloudEvent> findTsKvCloudEvents(TenantId tenantId, Long seqIdStart, Long seqIdEnd, TimePageLink pageLink);

}
