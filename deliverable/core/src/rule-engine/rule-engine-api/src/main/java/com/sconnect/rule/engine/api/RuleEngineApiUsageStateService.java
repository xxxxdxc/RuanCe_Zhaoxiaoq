// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api;

import com.sconnect.server.common.data.ApiUsageState;
import com.sconnect.server.common.data.id.ApiUsageStateId;
import com.sconnect.server.common.data.id.TenantId;

public interface RuleEngineApiUsageStateService {

    ApiUsageState findApiUsageStateById(TenantId tenantId, ApiUsageStateId id);

}
