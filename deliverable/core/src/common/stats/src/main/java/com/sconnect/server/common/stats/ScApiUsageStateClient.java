// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.stats;

import com.sconnect.server.common.data.ApiUsageState;
import com.sconnect.server.common.data.id.TenantId;

public interface ScApiUsageStateClient {

    ApiUsageState getApiUsageState(TenantId tenantId);

}
