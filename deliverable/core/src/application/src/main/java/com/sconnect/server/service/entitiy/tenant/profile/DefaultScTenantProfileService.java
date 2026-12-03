// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.tenant.profile;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.User;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;
import com.sconnect.server.dao.tenant.TenantProfileService;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.exception.DataValidationException;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;
import com.sconnect.server.service.entitiy.queue.ScQueueService;

import java.util.List;

import static com.sconnect.server.common.data.EntityType.TENANT_PROFILE;

@Slf4j
@Service
@ScCoreComponent
@AllArgsConstructor
public class DefaultScTenantProfileService extends AbstractScEntityService implements ScTenantProfileService {
    private final ScQueueService scQueueService;
    private final TenantProfileService tenantProfileService;
    private final TenantService tenantService;
    private final ScTenantProfileCache tenantProfileCache;

    @Override
    public TenantProfile
    save(TenantId tenantId, TenantProfile tenantProfile, TenantProfile oldTenantProfile, User user) throws SconnectException {
        ActionType actionType = tenantProfile.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        try {
            TenantProfile savedTenantProfile = checkNotNull(tenantProfileService.saveTenantProfile(tenantId, tenantProfile));
            tenantProfileCache.put(savedTenantProfile);
            logEntityActionService.logEntityAction(tenantId, savedTenantProfile.getId(), savedTenantProfile, null,
                    actionType, user);

            List<TenantId> tenantIds = tenantService.findTenantIdsByTenantProfileId(savedTenantProfile.getId());
            scQueueService.updateQueuesByTenants(tenantIds, savedTenantProfile, oldTenantProfile);

            return savedTenantProfile;
        } catch (SconnectException e) {
            log.debug("Failed to save tenant profile because SconnectException [{}]", tenantProfile, e);
            logEntityActionService.logEntityAction(tenantId, getOrEmptyId(tenantProfile.getId(), TENANT_PROFILE), tenantProfile, actionType, user, e);
            throw e;
        } catch (DataValidationException e) {
            log.debug("Failed to save tenant profile because data validation [{}]", tenantProfile, e);
            logEntityActionService.logEntityAction(tenantId, getOrEmptyId(tenantProfile.getId(), TENANT_PROFILE), tenantProfile, actionType, user, e);
            throw new SconnectException(e.getMessage(), e, SconnectErrorCode.BAD_REQUEST_PARAMS);
        } catch (Exception e) {
            log.debug("Failed to save tenant profile because Exception [{}]", tenantProfile, e);
            logEntityActionService.logEntityAction(tenantId, getOrEmptyId(tenantProfile.getId(), TENANT_PROFILE), tenantProfile, actionType, user, e);
            throw new SconnectException(e.getMessage(), e, SconnectErrorCode.GENERAL);
        }

    }

    @Override
    public void delete(TenantId tenantId, @NotNull TenantProfile tenantProfile, User user) throws SconnectException {
        ActionType actionType = ActionType.DELETED;
        try {
            tenantProfileService.deleteTenantProfile(tenantId, tenantProfile.getId());
            logEntityActionService.logEntityAction(tenantId, tenantProfile.getId(), tenantProfile, null, actionType, user);
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, tenantProfile.getId(), tenantProfile, null, actionType, user, e);
            throw e;
        }
    }

    @Override
    public TenantProfile setDefaultTenantProfile(TenantId tenantId, @NotNull TenantProfile tenantProfile, User user) throws SconnectException {
        ActionType actionType = ActionType.UPDATED;
        try {
            TenantProfile savedTenantProfile = tenantProfileService.setDefaultTenantProfile(tenantId, tenantProfile.getId());
            logEntityActionService.logEntityAction(tenantId, tenantProfile.getId(), savedTenantProfile, null, actionType, user);
            return savedTenantProfile;
        } catch (DataValidationException e) {
            log.debug("Failed to set default tenant profile due to data validation [{}]", tenantProfile, e);
            logEntityActionService.logEntityAction(tenantId, tenantProfile.getId(), tenantProfile, actionType, user, e);
            throw new SconnectException(e.getMessage(), e, SconnectErrorCode.BAD_REQUEST_PARAMS);
        } catch (Exception e) {
            log.debug("Failed to set default tenant profile [{}]", tenantProfile, e);
            logEntityActionService.logEntityAction(tenantId, tenantProfile.getId(), tenantProfile, actionType, user, e);
            throw new SconnectException(e.getMessage(), e, SconnectErrorCode.GENERAL);
        }
    }
}
