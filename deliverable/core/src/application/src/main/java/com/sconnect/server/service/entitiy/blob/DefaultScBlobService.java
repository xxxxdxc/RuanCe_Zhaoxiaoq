// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.entitiy.blob;

import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.blob.BlobEntityInfo;
import com.sconnect.server.common.data.id.BlobEntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.blob.BlobEntityService;
import com.sconnect.server.service.entitiy.AbstractScEntityService;

@Service
@AllArgsConstructor
public class DefaultScBlobService extends AbstractScEntityService implements ScBlobService {

    private final BlobEntityService blobEntityService;

    @Override
    public void delete(BlobEntityInfo blobEntityInfo, User user) {
        TenantId tenantId = blobEntityInfo.getTenantId();
        BlobEntityId  blobEntityId = blobEntityInfo.getId();
        try {
            blobEntityService.deleteBlobEntity(tenantId, blobEntityId);

            logEntityActionService.logEntityAction(tenantId, blobEntityId, blobEntityInfo,
                    blobEntityInfo.getCustomerId(), ActionType.DELETED, user, blobEntityId.getId().toString());

        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.BLOB_ENTITY),
                    ActionType.DELETED, user, e, blobEntityId.getId().toString());
            throw e;
        }
    }
}
