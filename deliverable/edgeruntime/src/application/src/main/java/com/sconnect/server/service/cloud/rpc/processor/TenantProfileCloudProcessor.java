// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.TenantProfileId;
import com.sconnect.server.common.data.page.PageDataIterable;
import com.sconnect.server.common.data.tenant.profile.DefaultTenantProfileConfiguration;
import com.sconnect.server.gen.edge.v1.TenantProfileUpdateMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

import java.util.List;

@Slf4j
@Component
@ScCoreComponent
public class TenantProfileCloudProcessor extends BaseEdgeProcessor {

    public ListenableFuture<Void> processTenantProfileMsgFromCloud(TenantId tenantId, TenantProfileUpdateMsg tenantProfileUpdateMsg) {
        TenantProfile tenantProfileMsg = JacksonUtil.fromString(tenantProfileUpdateMsg.getEntity(), TenantProfile.class);
        if (tenantProfileMsg == null) {
            throw new RuntimeException("[{" + tenantId + "}] tenantProfileUpdateMsg {" + tenantProfileUpdateMsg + "} cannot be converted to tenant profile");
        }
        try {
            cloudSynchronizationManager.getSync().set(true);

            switch (tenantProfileUpdateMsg.getMsgType()) {
                case ENTITY_UPDATED_RPC_MESSAGE:
                    String tenantProfileMsgName = tenantProfileMsg.getName();
                    TenantProfile tenantProfileByName = findTenantProfileByName(tenantId, tenantProfileMsgName);
                    boolean removePreviousProfile = false;
                    if (tenantProfileByName != null && !tenantProfileByName.getId().equals(tenantProfileMsg.getId())) {
                        renamePreviousTenantProfile(tenantProfileByName);
                        removePreviousProfile = true;
                    }
                    TenantProfile tenantProfile = edgeCtx.getTenantProfileService().findTenantProfileById(tenantId, tenantProfileMsg.getId());
                    boolean isDefault = tenantProfileMsg.isDefault();
                    if (tenantProfile == null) {
                        tenantProfileMsg.setDefault(false);
                        edgeCtx.getTenantProfileService().saveTenantProfile(TenantId.SYS_TENANT_ID, tenantProfileMsg);
                    }
                    if (isDefault) {
                        edgeCtx.getTenantProfileService().setDefaultTenantProfile(TenantId.SYS_TENANT_ID, tenantProfileMsg.getId());
                        tenantProfileMsg.setDefault(true);
                    }

                    clearRateLimitsProfileConfiguration(tenantProfileMsg);

                    if (removePreviousProfile) {
                        updateTenants(tenantProfileMsg.getId(), tenantProfileByName.getId());
                        edgeCtx.getTenantProfileService().deleteTenantProfile(tenantId, tenantProfileByName.getId());
                    }

                    TenantProfile savedTenantProfile = edgeCtx.getTenantProfileService().saveTenantProfile(TenantId.SYS_TENANT_ID, tenantProfileMsg);
                    edgeCtx.getTenantProfileCache().put(savedTenantProfile);

                    break;
                case UNRECOGNIZED:
                    return handleUnsupportedMsgType(tenantProfileUpdateMsg.getMsgType());
            }
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
        return Futures.immediateFuture(null);
    }

    private void clearRateLimitsProfileConfiguration(TenantProfile tenantProfile) {
        DefaultTenantProfileConfiguration configuration =
                (DefaultTenantProfileConfiguration) tenantProfile.getProfileData().getConfiguration();

        // Clear all rate limit related configurations by setting them to null
        configuration.setTransportTenantMsgRateLimit(null);
        configuration.setTransportDeviceMsgRateLimit(null);
        configuration.setTransportTenantTelemetryMsgRateLimit(null);
        configuration.setTransportDeviceTelemetryMsgRateLimit(null);

        configuration.setTransportTenantTelemetryDataPointsRateLimit(null);
        configuration.setTransportDeviceTelemetryDataPointsRateLimit(null);
        configuration.setTenantServerRestLimitsConfiguration(null);
        configuration.setCustomerServerRestLimitsConfiguration(null);
        configuration.setTenantEntityExportRateLimit(null);
        configuration.setTenantEntityImportRateLimit(null);
        configuration.setWsUpdatesPerSessionRateLimit(null);
        configuration.setCassandraReadQueryTenantCoreRateLimits(null);
        configuration.setCassandraWriteQueryTenantCoreRateLimits(null);
        configuration.setCassandraReadQueryTenantRuleEngineRateLimits(null);
        configuration.setCassandraWriteQueryTenantRuleEngineRateLimits(null);
        configuration.setTenantNotificationRequestsRateLimit(null);
        configuration.setTenantNotificationRequestsPerRuleRateLimit(null);
        configuration.setEdgeEventRateLimits(null);
        configuration.setEdgeEventRateLimitsPerEdge(null);

        configuration.setRpcTtlDays(0);
        configuration.setMaxJSExecutions(0);
        configuration.setMaxREExecutions(0);
        configuration.setMaxDPStorageDays(0);
        configuration.setMaxScExpressionExecutions(0);
        configuration.setQueueStatsTtlDays(0);
        configuration.setMaxTransportMessages(0);
        configuration.setDefaultStorageTtlDays(0);
        configuration.setMaxTransportDataPoints(0);
        configuration.setRuleEngineExceptionsTtlDays(0);
        configuration.setMaxRuleNodeExecutionsPerMessage(0);

        tenantProfile.getProfileData().setConfiguration(configuration);
    }

    private TenantProfile findTenantProfileByName(TenantId tenantId, String name) {
        PageDataIterable<TenantProfile> tenantProfiles = new PageDataIterable<>(
                link -> edgeCtx.getTenantProfileService().findTenantProfiles(tenantId, link), 1000);

        for (TenantProfile tenantProfile : tenantProfiles) {
            if (tenantProfile.getName().equals(name)) {
                return tenantProfile;
            }
        }
        return null;
    }

    private void renamePreviousTenantProfile(TenantProfile tenantProfileByName) {
        tenantProfileByName.setName(tenantProfileByName.getName() + StringUtils.randomAlphanumeric(15));
        edgeCtx.getTenantProfileService().saveTenantProfile(TenantId.SYS_TENANT_ID, tenantProfileByName);
    }

    private void updateTenants(TenantProfileId newTenantProfileId, TenantProfileId oldTenantProfileId) {
        List<TenantId> tenantIdList = edgeCtx.getTenantService().findTenantIdsByTenantProfileId(oldTenantProfileId);
        PageDataIterable<Tenant> tenants = new PageDataIterable<>(link -> edgeCtx.getTenantService().findTenants(link), 1000);
        for (Tenant tenant : tenants) {
            if (tenantIdList.contains(tenant.getId())) {
                tenant.setTenantProfileId(newTenantProfileId);
                edgeCtx.getTenantService().saveTenant(tenant);
                edgeCtx.getTenantProfileCache().evict(tenant.getId());
            }
        }
    }

}
