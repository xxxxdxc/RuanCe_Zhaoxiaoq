// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.processor.settings;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.AdminSettings;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.AdminSettingsId;
import com.sconnect.server.gen.edge.v1.AdminSettingsUpdateMsg;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.EdgeVersion;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

import java.util.Set;

@Slf4j
@Component
@ScCoreComponent
public class AdminSettingsEdgeProcessor extends BaseEdgeProcessor {

    private static final Set<String> EDGE_SYNCED_SETTINGS_KEYS = Set.of("general", "connectivity");

    @Override
    public DownlinkMsg convertEdgeEventToDownlink(EdgeEvent edgeEvent, EdgeVersion edgeVersion) {
        AdminSettings adminSettings = null;
        if (edgeEvent.getEntityId() != null) {
            AdminSettingsId adminSettingsId = new AdminSettingsId(edgeEvent.getEntityId());
            adminSettings = edgeCtx.getAdminSettingsService().findAdminSettingsById(edgeEvent.getTenantId(), adminSettingsId);
        } else if (edgeEvent.getBody() != null && !edgeEvent.getBody().isEmpty()) {
            // legacy
            adminSettings = JacksonUtil.convertValue(edgeEvent.getBody(), AdminSettings.class);
        }
        if (adminSettings == null) {
            return null;
        }
        if (!EDGE_SYNCED_SETTINGS_KEYS.contains(adminSettings.getKey())) {
            log.trace("Skipping admin settings [{}] sync to edge [{}] - not in the edge allow-list",
                    adminSettings.getKey(), edgeEvent.getEdgeId());
            return null;
        }
        AdminSettingsUpdateMsg msg = AdminSettingsUpdateMsg.newBuilder().setEntity(JacksonUtil.toString(adminSettings)).build();
        return DownlinkMsg.newBuilder()
                .setDownlinkMsgId(EdgeUtils.nextPositiveInt())
                .addAdminSettingsUpdateMsg(msg)
                .build();
    }

    @Override
    public EdgeEventType getEdgeEventType() {
        return EdgeEventType.ADMIN_SETTINGS;
    }

}
