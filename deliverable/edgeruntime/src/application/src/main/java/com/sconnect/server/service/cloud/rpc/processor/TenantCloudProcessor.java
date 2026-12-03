// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.cloud.rpc.processor;

import com.datastax.oss.driver.api.core.uuid.Uuids;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.wl.LoginWhiteLabelingParams;
import com.sconnect.server.common.data.wl.WhiteLabelingParams;
import com.sconnect.server.dao.usagerecord.ApiUsageStateService;
import com.sconnect.server.dao.wl.WhiteLabelingService;
import com.sconnect.server.gen.edge.v1.TenantUpdateMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;
import com.sconnect.server.service.security.auth.jwt.settings.JwtSettingsService;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
@ScCoreComponent
public class TenantCloudProcessor extends BaseEdgeProcessor {

    @Autowired
    private ApiUsageStateService apiUsageStateService;

    @Autowired
    private WhiteLabelingService whiteLabelingService;

    public void createTenantIfNotExists(TenantId tenantId) throws Exception {
        try {
            cloudSynchronizationManager.getSync().set(true);
            Tenant tenant = edgeCtx.getTenantService().findTenantById(tenantId);
            if (tenant != null) {
                return;
            }
            tenant = new Tenant();
            tenant.setTitle("Tenant");
            tenant.setId(tenantId);
            tenant.setCreatedTime(Uuids.unixTimestamp(tenantId.getId()));
            // The id comes from the cloud, so the regular save path would treat this as an
            // update of a row that does not exist yet and reject it.
            Tenant savedTenant = edgeCtx.getTenantService().createTenantWithId(tenant);
            edgeCtx.getTenantProfileCache().evict(savedTenant.getId());

            try {
                apiUsageStateService.createDefaultApiUsageState(savedTenant.getId(), null);
            } catch (Exception ignored) {}

            tryCreateEntityGroupAll(savedTenant, EntityType.CUSTOMER);
            tryCreateEntityGroupAll(savedTenant, EntityType.ASSET);
            tryCreateEntityGroupAll(savedTenant, EntityType.DEVICE);
            tryCreateEntityGroupAll(savedTenant, EntityType.ENTITY_VIEW);
            tryCreateEntityGroupAll(savedTenant, EntityType.EDGE);
            tryCreateEntityGroupAll(savedTenant, EntityType.DASHBOARD);
            tryCreateEntityGroupAll(savedTenant, EntityType.USER);

            requestForAdditionalData(tenantId, tenantId).get();
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
    }

    private void tryCreateEntityGroupAll(Tenant tenant, EntityType entityType) {
        try {
            edgeCtx.getEntityGroupService().createEntityGroupAll(tenant.getId(), tenant.getId(), entityType);
        } catch (Exception ignored) {}
    }

    public ListenableFuture<Void> processTenantMsgFromCloud(TenantUpdateMsg tenantUpdateMsg) {
        Tenant tenant = JacksonUtil.fromString(tenantUpdateMsg.getEntity(), Tenant.class);
        if (tenant == null) {
            throw new RuntimeException("[{" + TenantId.SYS_TENANT_ID + "}] tenantUpdateMsg {" + tenantUpdateMsg + "} cannot be converted to tenant");
        }
        try {
            cloudSynchronizationManager.getSync().set(true);

            switch (tenantUpdateMsg.getMsgType()) {
                case ENTITY_UPDATED_RPC_MESSAGE:
                    // On the very first sync the cloud sends the tenant as an update, while the
                    // edge database is still empty. Create the row locally first so the update
                    // validator has something to apply the payload to.
                    if (edgeCtx.getTenantService().findTenantById(tenant.getId()) == null) {
                        try {
                            createTenantIfNotExists(tenant.getId());
                        } catch (Exception e) {
                            throw new RuntimeException("Failed to create tenant " + tenant.getId() + " on first sync", e);
                        }
                    }
                    edgeCtx.getTenantService().saveTenant(tenant);
                    break;
                case UNRECOGNIZED:
                    return handleUnsupportedMsgType(tenantUpdateMsg.getMsgType());
            }
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
        return Futures.immediateFuture(null);
    }

    public void cleanUp() {
        try {
            cloudSynchronizationManager.getSync().set(true);
            log.debug("Starting clean up procedure");
            PageData<Tenant> tenants = edgeCtx.getTenantService().findTenants(new PageLink(Integer.MAX_VALUE));
            for (Tenant tenant : tenants.getData()) {
                removeTenantAttributes(tenant.getId());
                edgeCtx.getTenantService().deleteTenant(tenant.getId());
            }

            cleanUpSystemTenant();
            log.debug("Clean up procedure successfully finished!");
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
    }

    private void cleanUpSystemTenant() {
        removeSystemAdminSettings();
        edgeCtx.getQueueService().deleteQueuesByTenantId(TenantId.SYS_TENANT_ID);
        edgeCtx.getWidgetTypeService().deleteWidgetTypesByTenantId(TenantId.SYS_TENANT_ID);
        edgeCtx.getWidgetsBundleService().deleteWidgetsBundlesByTenantId(TenantId.SYS_TENANT_ID);
        removeTenantAttributes(TenantId.SYS_TENANT_ID);
        edgeCtx.getRoleService().deleteRolesByTenantId(TenantId.SYS_TENANT_ID);
        whiteLabelingService.saveSystemLoginWhiteLabelingParams(new LoginWhiteLabelingParams());
        whiteLabelingService.saveSystemWhiteLabelingParams(new WhiteLabelingParams());
        edgeCtx.getCustomTranslationService().deleteCustomTranslationByTenantId(TenantId.SYS_TENANT_ID);
    }

    private void removeSystemAdminSettings() {
        List<String> keys = new ArrayList<>();
        new PageDataIterable<>(pageLink -> edgeCtx.getAdminSettingsService().findAllByTenantId(TenantId.SYS_TENANT_ID, pageLink), 1024)
                .forEach(adminSettings -> keys.add(adminSettings.getKey()));
        keys.stream()
                .filter(key -> !JwtSettingsService.ADMIN_SETTINGS_JWT_KEY.equals(key))
                .forEach(key -> edgeCtx.getAdminSettingsService().deleteAdminSettingsByTenantIdAndKey(TenantId.SYS_TENANT_ID, key));
    }

    private void removeTenantAttributes(TenantId tenantId) {
        try {
            List<AttributeKvEntry> attributeKvEntries = edgeCtx.getAttributesService().findAll(tenantId, tenantId, AttributeScope.SERVER_SCOPE).get();
            List<String> attrKeys = attributeKvEntries.stream().map(KvEntry::getKey).collect(Collectors.toList());
            edgeCtx.getAttributesService().removeAll(tenantId, tenantId, AttributeScope.SERVER_SCOPE, attrKeys);
        } catch (Exception e) {
            log.error("Unable to remove tenant attributes", e);
        }
    }

}
