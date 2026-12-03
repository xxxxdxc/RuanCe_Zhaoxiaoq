// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.domain;

import lombok.AllArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.domain.Domain;
import com.sconnect.server.common.data.id.DomainId;
import com.sconnect.server.common.data.id.OAuth2ClientId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.domain.DomainService;
import com.sconnect.server.service.entitiy.AbstractScEntityService;

import java.util.List;

@Service
@AllArgsConstructor
public class DefaultScDomainService extends AbstractScEntityService implements ScDomainService {

    private final DomainService domainService;

    @Override
    public Domain save(Domain domain, List<OAuth2ClientId> oAuth2Clients, User user) throws Exception {
        ActionType actionType = domain.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        TenantId tenantId = domain.getTenantId();
        try {
            Domain savedDomain = checkNotNull(domainService.saveDomain(tenantId, domain));
            if (CollectionUtils.isNotEmpty(oAuth2Clients)) {
                domainService.updateOauth2Clients(domain.getTenantId(), savedDomain.getId(), oAuth2Clients);
            }
            logEntityActionService.logEntityAction(tenantId, savedDomain.getId(), savedDomain, actionType, user, oAuth2Clients);
            return savedDomain;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.DOMAIN), domain, actionType, user, e, oAuth2Clients);
            throw e;
        }
    }

    @Override
    public void updateOauth2Clients(Domain domain, List<OAuth2ClientId> oAuth2ClientIds, User user) {
        ActionType actionType = ActionType.UPDATED;
        TenantId tenantId = domain.getTenantId();
        DomainId domainId = domain.getId();
        try {
            domainService.updateOauth2Clients(tenantId, domainId, oAuth2ClientIds);
            logEntityActionService.logEntityAction(tenantId, domainId, domain, actionType, user, oAuth2ClientIds);
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, domainId, domain, actionType, user, e, oAuth2ClientIds);
            throw e;
        }
    }

    @Override
    public void delete(Domain domain, User user) {
        ActionType actionType = ActionType.DELETED;
        TenantId tenantId = domain.getTenantId();
        DomainId domainId = domain.getId();
        try {
            domainService.deleteDomainById(tenantId, domainId);
            logEntityActionService.logEntityAction(tenantId, domainId, domain, actionType, user);
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, domainId, domain, actionType, user, e);
            throw e;
        }
    }

}
