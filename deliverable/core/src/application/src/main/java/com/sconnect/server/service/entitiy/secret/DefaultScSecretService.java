// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.secret;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ScSecretDeleteResult;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.SecretId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.common.data.secret.SecretInfo;
import com.sconnect.server.dao.secret.SecretService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;

@Service
@ScCoreComponent
@AllArgsConstructor
public class DefaultScSecretService extends AbstractScEntityService implements ScSecretService {

    private final SecretService secretService;

    @Override
    public SecretInfo save(Secret secret, User user) throws SconnectException {
        ActionType actionType = secret.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        TenantId tenantId = secret.getTenantId();
        try {
            SecretInfo savedSecret = new SecretInfo(checkNotNull(secretService.saveSecret(tenantId, secret)));
            logEntityActionService.logEntityAction(tenantId, savedSecret.getId(), savedSecret, actionType, user);
            return savedSecret;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.SECRET), secret, actionType, user, e);
            throw e;
        }
    }

    @Override
    public ScSecretDeleteResult delete(SecretInfo secretInfo, User user) {
        ActionType actionType = ActionType.DELETED;
        TenantId tenantId = secretInfo.getTenantId();
        SecretId secretId = secretInfo.getId();
        try {
            ScSecretDeleteResult result = secretService.deleteSecret(tenantId, secretInfo);
            if (result.isSuccess()) {
                logEntityActionService.logEntityAction(tenantId, secretId, secretInfo, actionType, user, secretId.toString());
            }
            return result;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.SECRET), actionType, user, e, secretId.toString());
            throw e;
        }
    }

}
