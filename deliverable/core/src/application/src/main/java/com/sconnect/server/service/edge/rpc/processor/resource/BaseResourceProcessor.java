// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.processor.resource;

import com.datastax.oss.driver.api.core.uuid.Uuids;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.gen.edge.v1.ResourceUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

@Slf4j
public abstract class BaseResourceProcessor extends BaseEdgeProcessor {

    @Autowired
    private DataValidator<ScResource> resourceValidator;

    protected boolean saveOrUpdateScResource(TenantId tenantId, ScResourceId scResourceId, ResourceUpdateMsg resourceUpdateMsg) {
        boolean resourceKeyUpdated = false;
        try {
            ScResource resource = JacksonUtil.fromString(resourceUpdateMsg.getEntity(), ScResource.class, true);
            if (resource == null) {
                throw new RuntimeException("[{" + tenantId + "}] resourceUpdateMsg {" + resourceUpdateMsg + " } cannot be converted to resource");
            }
            boolean created = false;
            ScResource resourceById = edgeCtx.getResourceService().findResourceById(tenantId, scResourceId);
            if (resourceById == null) {
                resource.setCreatedTime(Uuids.unixTimestamp(scResourceId.getId()));
                created = true;
                resource.setId(null);
            } else {
                resource.setId(scResourceId);
            }
            String resourceKey = resource.getResourceKey();
            ResourceType resourceType = resource.getResourceType();
            if (!created && !resourceType.isUpdatable()) {
                resource.setData(null);
            }
            PageDataIterable<ScResource> resourcesIterable = new PageDataIterable<>(
                    link -> edgeCtx.getResourceService().findTenantResourcesByResourceTypeAndPageLink(tenantId, resourceType, link), 1024);
            for (ScResource scResource : resourcesIterable) {
                if (scResource.getResourceKey().equals(resourceKey) && !scResourceId.equals(scResource.getId())) {
                    resourceKey = StringUtils.randomAlphabetic(15) + "_" + resourceKey;
                    log.warn("[{}] Resource with resource type {} and key {} already exists. Renaming resource key to {}",
                            tenantId, resourceType, resource.getResourceKey(), resourceKey);
                    resourceKeyUpdated = true;
                }
            }
            resource.setResourceKey(resourceKey);
            resourceValidator.validate(resource, ScResourceInfo::getTenantId);
            if (created) {
                resource.setId(scResourceId);
            }
            edgeCtx.getResourceService().saveResource(resource, false);
        } catch (Exception e) {
            log.error("[{}] Failed to process resource update msg [{}]", tenantId, resourceUpdateMsg, e);
            throw e;
        }
        return resourceKeyUpdated;
    }

}
