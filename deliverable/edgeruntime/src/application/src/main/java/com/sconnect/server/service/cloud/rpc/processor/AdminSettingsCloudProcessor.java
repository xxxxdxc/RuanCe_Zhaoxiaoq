// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.AdminSettings;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.AdminSettingsUpdateMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

@Slf4j
@Component
@ScCoreComponent
public class AdminSettingsCloudProcessor extends BaseEdgeProcessor {

    public ListenableFuture<Void> processAdminSettingsMsgFromCloud(TenantId tenantId, AdminSettingsUpdateMsg adminSettingsUpdateMsg) {
        AdminSettings adminSettingsMsg = JacksonUtil.fromString(adminSettingsUpdateMsg.getEntity(), AdminSettings.class);
        if (adminSettingsMsg == null) {
            throw new RuntimeException("[{" + tenantId + "}] adminSettingsUpdateMsg {" + adminSettingsUpdateMsg + " } cannot be converted to admin settings");
        }
        AdminSettings adminSettingsFromDb = edgeCtx.getAdminSettingsService().findAdminSettingsByKey(adminSettingsMsg.getTenantId(), adminSettingsMsg.getKey());
        if (adminSettingsFromDb != null && !adminSettingsFromDb.getId().equals(adminSettingsMsg.getId())) {
            edgeCtx.getAdminSettingsService().deleteAdminSettingsByTenantIdAndKey(adminSettingsMsg.getTenantId(), adminSettingsMsg.getKey());
        }
        edgeCtx.getAdminSettingsService().saveAdminSettings(adminSettingsMsg.getTenantId(), adminSettingsMsg);
        return Futures.immediateFuture(null);
    }

}
