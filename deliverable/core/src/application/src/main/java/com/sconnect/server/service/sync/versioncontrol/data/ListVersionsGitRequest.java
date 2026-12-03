// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.versioncontrol.data;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.sync.versioncontrol.EntityVersion;

public class ListVersionsGitRequest extends PendingGitRequest<PageData<EntityVersion>> {

    public ListVersionsGitRequest(TenantId tenantId) {
        super(tenantId);
    }

}
