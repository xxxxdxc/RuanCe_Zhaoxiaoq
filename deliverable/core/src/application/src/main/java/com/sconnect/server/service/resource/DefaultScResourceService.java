// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.resource;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ResourceExportData;
import com.sconnect.server.common.data.ResourceType;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceDeleteResult;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.lwm2m.LwM2mObject;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.widget.WidgetTypeDetails;
import com.sconnect.server.dao.resource.ImageService;
import com.sconnect.server.dao.resource.ResourceService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.permission.AccessControlService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.sconnect.server.dao.device.DeviceServiceImpl.INCORRECT_TENANT_ID;
import static com.sconnect.server.dao.service.Validator.validateId;
import static com.sconnect.server.utils.LwM2mObjectModelUtils.toLwM2mObject;
import static com.sconnect.server.utils.LwM2mObjectModelUtils.toLwm2mResource;

@Slf4j
@Service
@ScCoreComponent
@RequiredArgsConstructor
public class DefaultScResourceService extends AbstractScEntityService implements ScResourceService {

    private final ResourceService resourceService;
    private final ImageService imageService;
    private final ScImageService scImageService;
    private final AccessControlService accessControlService;

    @Override
    public ScResourceInfo save(ScResource resource, SecurityUser user) throws SconnectException {
        if (resource.getResourceType() == ResourceType.IMAGE) {
            throw new IllegalArgumentException("Image resource type is not supported");
        }
        ActionType actionType = resource.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        TenantId tenantId = resource.getTenantId();
        try {
            if (ResourceType.LWM2M_MODEL.equals(resource.getResourceType()) && resource.getId() == null) {
                toLwm2mResource(resource);
            } else if (resource.getResourceKey() == null) {
                resource.setResourceKey(resource.getFileName());
            }
            ScResourceInfo savedResource = new ScResourceInfo(resourceService.saveResource(resource));
            logEntityActionService.logEntityAction(tenantId, savedResource.getId(), savedResource, actionType, user);
            return savedResource;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.SC_RESOURCE), new ScResourceInfo(resource), actionType, user, e);
            throw e;
        }
    }

    @Override
    public ScResourceDeleteResult delete(ScResourceInfo scResource, boolean force, User user) {
        if (scResource.getResourceType() == ResourceType.IMAGE) {
            throw new IllegalArgumentException("Image resource type is not supported");
        }
        ActionType actionType = ActionType.DELETED;
        ScResourceId resourceId = scResource.getId();
        TenantId tenantId = scResource.getTenantId();
        try {
            ScResourceDeleteResult result = resourceService.deleteResource(tenantId, resourceId, force);
            if (result.isSuccess()) {
                logEntityActionService.logEntityAction(tenantId, resourceId, scResource, actionType, user, resourceId.toString());
            }
            return result;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.SC_RESOURCE),
                    actionType, user, e, resourceId.toString());
            throw e;
        }
    }

    @Override
    public List<LwM2mObject> findLwM2mObject(TenantId tenantId, String sortOrder, String sortProperty, String[] objectIds) {
        log.trace("Executing findByTenantId [{}]", tenantId);
        validateId(tenantId, id -> INCORRECT_TENANT_ID + id);
        List<ScResource> resources = resourceService.findTenantResourcesByResourceTypeAndObjectIds(tenantId, ResourceType.LWM2M_MODEL,
                objectIds);
        return resources.stream()
                .flatMap(s -> Stream.ofNullable(toLwM2mObject(s, false)))
                .sorted(getComparator(sortProperty, sortOrder))
                .collect(Collectors.toList());
    }

    @Override
    public List<LwM2mObject> findLwM2mObjectPage(TenantId tenantId, String sortProperty, String sortOrder, PageLink pageLink) {
        log.trace("Executing findByTenantId [{}]", tenantId);
        validateId(tenantId, id -> INCORRECT_TENANT_ID + id);
        PageData<ScResource> resourcePageData = resourceService.findTenantResourcesByResourceTypeAndPageLink(tenantId, ResourceType.LWM2M_MODEL, pageLink);
        return resourcePageData.getData().stream()
                .flatMap(s -> Stream.ofNullable(toLwM2mObject(s, false)))
                .sorted(getComparator(sortProperty, sortOrder))
                .collect(Collectors.toList());
    }

    @Override
    public List<ResourceExportData> exportResources(Dashboard dashboard, SecurityUser user) throws SconnectException {
        return exportResources(() -> imageService.getUsedImages(dashboard), () -> resourceService.getUsedResources(user.getTenantId(), dashboard), user);
    }

    @Override
    public List<ResourceExportData> exportResources(WidgetTypeDetails widgetTypeDetails, SecurityUser user) throws SconnectException {
        return exportResources(() -> imageService.getUsedImages(widgetTypeDetails), () -> resourceService.getUsedResources(user.getTenantId(), widgetTypeDetails), user);
    }

    @Override
    public void importResources(List<ResourceExportData> resources, SecurityUser user) throws Exception {
        for (ResourceExportData resourceData : resources) {
            ScResourceInfo resourceInfo;
            if (resourceData.getType() == ResourceType.IMAGE) {
                resourceInfo = scImageService.importImage(resourceData, true, user);
            } else {
                resourceInfo = importResource(resourceData, user);
            }
            resourceData.setNewLink(resourceInfo.getLink());
        }
    }

    private <T> List<ResourceExportData> exportResources(Supplier<Collection<ScResourceInfo>> imagesProcessor,
                                                         Supplier<Collection<ScResourceInfo>> resourcesProcessor,
                                                         SecurityUser user) throws SconnectException {
        List<ScResourceInfo> resources = new ArrayList<>();
        resources.addAll(imagesProcessor.get());
        resources.addAll(resourcesProcessor.get());
        for (ScResourceInfo resourceInfo : resources) {
            accessControlService.checkPermission(user, Resource.SC_RESOURCE, Operation.READ, resourceInfo.getId(), resourceInfo);
        }

        return resourceService.exportResources(user.getTenantId(), resources);
    }

    private ScResourceInfo importResource(ResourceExportData resourceData, SecurityUser user) throws SconnectException {
        ScResource resource = resourceService.toResource(user.getTenantId(), resourceData);
        if (resource.getData() != null) {
            accessControlService.checkPermission(user, Resource.SC_RESOURCE, Operation.CREATE, null, resource);
            return save(resource, user);
        } else {
            accessControlService.checkPermission(user, Resource.SC_RESOURCE, Operation.READ, resource.getId(), resource);
            return resource;
        }
    }

    private Comparator<? super LwM2mObject> getComparator(String sortProperty, String sortOrder) {
        Comparator<LwM2mObject> comparator;
        if ("name".equals(sortProperty)) {
            comparator = Comparator.comparing(LwM2mObject::getName);
        } else {
            comparator = Comparator.comparingLong(LwM2mObject::getId);
        }
        return "DESC".equals(sortOrder) ? comparator.reversed() : comparator;
    }

}
