// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.versioncontrol.data;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.sync.versioncontrol.VersionedEntityInfo;

import java.util.List;

public class ListEntitiesGitRequest extends PendingGitRequest<List<VersionedEntityInfo>> {

    public ListEntitiesGitRequest(TenantId tenantId) {
        super(tenantId);
    }

}
