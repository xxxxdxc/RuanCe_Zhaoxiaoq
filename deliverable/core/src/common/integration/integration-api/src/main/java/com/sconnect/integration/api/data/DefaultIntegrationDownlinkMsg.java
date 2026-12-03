// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.data;

import lombok.Data;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.ScMsg;

@Data
public class DefaultIntegrationDownlinkMsg implements IntegrationDownlinkMsg {

    private final TenantId tenantId;
    private final IntegrationId integrationId;
    private final ScMsg scMsg;
    private final String entityName;

    @Override
    public EntityId getEntityId() {
        return scMsg.getOriginator();
    }
}
