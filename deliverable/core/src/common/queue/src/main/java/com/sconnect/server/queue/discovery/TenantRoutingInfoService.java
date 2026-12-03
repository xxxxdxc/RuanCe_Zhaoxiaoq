// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.discovery;

import com.sconnect.server.common.data.id.TenantId;

public interface TenantRoutingInfoService {

    TenantRoutingInfo getRoutingInfo(TenantId tenantId);

}
