// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.data;

import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IntegrationId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.ScMsg;

import java.io.Serializable;

/**
 * Created by ashvayka on 22.02.18.
 */
public interface IntegrationDownlinkMsg extends Serializable {

    TenantId getTenantId();

    IntegrationId getIntegrationId();

    EntityId getEntityId();

    ScMsg getScMsg();

    String getEntityName();

}
