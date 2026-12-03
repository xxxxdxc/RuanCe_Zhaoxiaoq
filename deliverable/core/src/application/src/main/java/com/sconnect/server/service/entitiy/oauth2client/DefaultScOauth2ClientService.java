// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.oauth2client;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.OAuth2ClientId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.oauth2.OAuth2Client;
import com.sconnect.server.dao.oauth2.OAuth2ClientService;
import com.sconnect.server.service.entitiy.AbstractScEntityService;

@Service
@AllArgsConstructor
public class DefaultScOauth2ClientService extends AbstractScEntityService implements ScOauth2ClientService {

    private final OAuth2ClientService oAuth2ClientService;

    @Override
    public OAuth2Client save(OAuth2Client oAuth2Client, User user) throws Exception {
        ActionType actionType = oAuth2Client.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        TenantId tenantId = oAuth2Client.getTenantId();
        try {
            OAuth2Client savedClient = checkNotNull(oAuth2ClientService.saveOAuth2Client(tenantId, oAuth2Client));
            logEntityActionService.logEntityAction(tenantId, savedClient.getId(), savedClient, actionType, user);
            return savedClient;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.OAUTH2_CLIENT), oAuth2Client, actionType, user, e);
            throw e;
        }
    }

    @Override
    public void delete(OAuth2Client oAuth2Client, User user) {
        ActionType actionType = ActionType.DELETED;
        TenantId tenantId = oAuth2Client.getTenantId();
        OAuth2ClientId oAuth2ClientId = oAuth2Client.getId();
        try {
            oAuth2ClientService.deleteOAuth2ClientById(tenantId, oAuth2ClientId);
            logEntityActionService.logEntityAction(tenantId, oAuth2ClientId, oAuth2Client, actionType, user);
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, oAuth2ClientId, oAuth2Client, actionType, user, e);
            throw e;
        }
    }
}
