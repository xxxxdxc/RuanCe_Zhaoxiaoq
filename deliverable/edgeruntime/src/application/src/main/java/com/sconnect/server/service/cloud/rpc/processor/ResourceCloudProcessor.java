// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.util.Pair;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.cloud.CloudEventType;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.gen.edge.v1.ResourceUpdateMsg;
import com.sconnect.server.gen.edge.v1.UpdateMsgType;
import com.sconnect.server.gen.edge.v1.UplinkMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.EdgeMsgConstructorUtils;
import com.sconnect.server.service.edge.rpc.processor.resource.BaseResourceProcessor;

import java.util.UUID;

@Slf4j
@Component
@ScCoreComponent
public class ResourceCloudProcessor extends BaseResourceProcessor {

    public ListenableFuture<Void> processResourceMsgFromCloud(TenantId tenantId, ResourceUpdateMsg resourceUpdateMsg) {
        ScResourceId scResourceId = new ScResourceId(new UUID(resourceUpdateMsg.getIdMSB(), resourceUpdateMsg.getIdLSB()));
        try {
            cloudSynchronizationManager.getSync().set(true);
            switch (resourceUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE:
                case ENTITY_UPDATED_RPC_MESSAGE:
                    ScResource scResource = JacksonUtil.fromString(resourceUpdateMsg.getEntity(), ScResource.class);
                    if (scResource == null) {
                        throw new RuntimeException("[{" + tenantId + "}] resourceUpdateMsg {" + resourceUpdateMsg + "} cannot be converted to xy resource");
                    }
                    deleteSystemResourceIfAlreadyExists(scResourceId, scResource.getResourceType(), scResource.getResourceKey());
                    Pair<Boolean, ScResourceId> resultPair = renamePreviousResource(tenantId, scResourceId, scResource.getResourceType(), scResource.getResourceKey());
                    super.saveOrUpdateTbResource(tenantId, scResourceId, resourceUpdateMsg);
                    if (resultPair.getFirst()) {
                        edgeCtx.getResourceService().deleteResource(tenantId, resultPair.getSecond(), true);
                    }
                    break;
                case ENTITY_DELETED_RPC_MESSAGE:
                    ScResource scResourceToDelete = edgeCtx.getResourceService().findResourceById(tenantId, scResourceId);
                    if (scResourceToDelete != null) {
                        edgeCtx.getResourceService().deleteResource(tenantId, scResourceId, true);
                    }
                    break;
                case UNRECOGNIZED:
                    return handleUnsupportedMsgType(resourceUpdateMsg.getMsgType());
            }
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
        return Futures.immediateFuture(null);
    }

    private Pair<Boolean, ScResourceId> renamePreviousResource(TenantId tenantId, ScResourceId scResourceId, ResourceType resourceType, String resourceKey) {
        PageDataIterable<ScResource> resourcesIterable = new PageDataIterable<>(link -> edgeCtx.getResourceService().findTenantResourcesByResourceTypeAndPageLink(tenantId, resourceType, link), 1024);
        for (ScResource scResource : resourcesIterable) {
            if (scResource.getResourceKey().equals(resourceKey) && !scResourceId.equals(scResource.getId())) {
                scResource.setResourceKey(StringUtils.randomAlphanumeric(15) + resourceKey);
                edgeCtx.getResourceService().saveResource(scResource, false);
                return Pair.of(true, scResource.getId());
            }
        }
        return Pair.of(false, new ScResourceId(UUID.randomUUID()));
    }

    private void deleteSystemResourceIfAlreadyExists(ScResourceId scResourceId, ResourceType resourceType, String resourceKey) {
        PageDataIterable<ScResource> entityIdsIterator = new PageDataIterable<>(link -> edgeCtx.getResourceService().findAllTenantResources(TenantId.SYS_TENANT_ID, link), 1024);
        for (ScResource resource : entityIdsIterator) {
            if (resource.getResourceType().equals(resourceType) && resource.getResourceKey().equals(resourceKey) && !resource.getId().equals(scResourceId)) {
                edgeCtx.getResourceService().deleteResource(TenantId.SYS_TENANT_ID, resource.getId(), true);
                break;
            }
        }
    }

    @Override
    public UplinkMsg convertCloudEventToUplink(CloudEvent cloudEvent) {
        ScResourceId scResourceId = new ScResourceId(cloudEvent.getEntityId());
        switch (cloudEvent.getAction()) {
            case ADDED, UPDATED -> {
                ScResource scResource = edgeCtx.getResourceService().findResourceById(cloudEvent.getTenantId(), scResourceId);
                if (scResource != null) {
                    UpdateMsgType msgType = getUpdateMsgType(cloudEvent.getAction());
                    ResourceUpdateMsg resourceUpdateMsg = EdgeMsgConstructorUtils.constructResourceUpdatedMsg(msgType, scResource);
                    return UplinkMsg.newBuilder()
                            .setUplinkMsgId(EdgeUtils.nextPositiveInt())
                            .addResourceUpdateMsg(resourceUpdateMsg)
                            .build();
                }
            }
        }
        return null;
    }

    @Override
    public CloudEventType getCloudEventType() {
        return CloudEventType.SC_RESOURCE;
    }

}
