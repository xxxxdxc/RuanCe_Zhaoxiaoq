// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.user.cache;

import com.sconnect.server.common.data.UserAuthDetails;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;

public interface UserAuthDetailsCache {

    UserAuthDetails getUserAuthDetails(TenantId tenantId, UserId userId);

}
