// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration.downlink;

import com.sconnect.integration.api.data.DownLinkMsg;
import com.sconnect.integration.api.data.IntegrationDownlinkMsg;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.IntegrationId;

/**
 * Created by ashvayka on 22.02.18.
 */
public interface DownlinkCacheService {

    DownLinkMsg get(IntegrationId integrationId, EntityId entityId);

    DownLinkMsg put(IntegrationDownlinkMsg msg);

    void remove(IntegrationId integrationId, EntityId entityId);

}
