// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.custommenu;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.CustomMenuDeleteResult;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.menu.CMAssigneeType;
import com.sconnect.server.common.data.menu.CustomMenu;
import com.sconnect.server.common.data.menu.CustomMenuInfo;
import com.sconnect.server.dao.menu.CustomMenuCacheEvictEvent;
import com.sconnect.server.dao.menu.CustomMenuCacheKey;
import com.sconnect.server.dao.menu.CustomMenuService;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractEtagCacheService;

import java.util.List;

@Service
@Slf4j
@ScCoreComponent
public class DefaultScCustomMenuService extends AbstractEtagCacheService<CustomMenuCacheKey> implements ScCustomMenuService {

    private final CustomMenuService customMenuService;
    private final ScClusterService clusterService;


    public DefaultScCustomMenuService(ScClusterService clusterService, CustomMenuService customMenuService,
                                      @Value("${cache.customMenu.etag.timeToLiveInMinutes:44640}") int cacheTtl,
                                      @Value("${cache.customMenu.etag.maxSize:1000000}") int cacheMaxSize) {
        super(cacheTtl, cacheMaxSize);
        this.clusterService = clusterService;
        this.customMenuService = customMenuService;
    }

    @Override
    public CustomMenu createCustomMenu(CustomMenuInfo customMenuInfo, List<EntityId> assignToList, boolean force) throws SconnectException {
        return customMenuService.createCustomMenu(customMenuInfo, assignToList, force);
    }

    @Override
    public CustomMenu updateCustomMenu(CustomMenu customMenu, boolean force) throws SconnectException {
        return customMenuService.updateCustomMenu(customMenu, force);
    }

    @Override
    public void updateAssigneeList(CustomMenu oldCustomMenu, CMAssigneeType newAssigneeType, List<EntityId> newAssignToList, String[] userGroupNames, boolean force) throws SconnectException {
        customMenuService.updateAssigneeList(oldCustomMenu, newAssigneeType, newAssignToList, userGroupNames, force);
    }

    @Override
    public CustomMenuDeleteResult deleteCustomMenu(CustomMenu customMenu, boolean force) {
        return customMenuService.deleteCustomMenu(customMenu, force);
    }

    @Override
    public void evictETags(CustomMenuCacheKey cacheKey) {
        if (cacheKey.getUserId() != null) {
            invalidateByFilter(key -> cacheKey.getUserId().equals(key.getUserId()));
        } else if (cacheKey.getCustomerId() != null) {
            invalidateByFilter(key -> cacheKey.getCustomerId().equals(key.getCustomerId()));
        } else if (cacheKey.getTenantId().isSysTenantId()) {
            etagCache.invalidateAll();
        } else {
            invalidateByFilter(key -> cacheKey.getTenantId().equals(key.getTenantId()));
        }
    }

    private void evictFromCache(TenantId tenantId) {
        evictETags(CustomMenuCacheKey.forTenant(tenantId));
        clusterService.broadcastToCore(TransportProtos.ToCoreNotificationMsg.newBuilder()
                .setCustomMenuCacheInvalidateMsg(TransportProtos.CustomMenuCacheInvalidateMsg.newBuilder()
                        .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                        .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                        .build())
                .build());
    }

    @TransactionalEventListener(classes = CustomMenuCacheEvictEvent.class, fallbackExecution = true)
    public void handleEvictEvent(CustomMenuCacheEvictEvent event) {
        evictFromCache(event.tenantId());
    }

}
