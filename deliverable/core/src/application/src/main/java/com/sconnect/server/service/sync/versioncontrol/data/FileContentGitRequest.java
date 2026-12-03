// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.sync.versioncontrol.data;

import lombok.Getter;
import com.sconnect.server.common.data.id.TenantId;

@Getter
public class FileContentGitRequest extends PendingGitRequest<String> {

    private final String versionId;
    private final String path;

    public FileContentGitRequest(TenantId tenantId, String versionId, String path) {
        super(tenantId);
        this.versionId = versionId;
        this.path = path;
    }
}
