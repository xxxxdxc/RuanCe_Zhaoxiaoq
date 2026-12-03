// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.limits;

import lombok.Data;
import com.sconnect.server.common.data.id.TenantId;

@Data
public class EntityLimitKey {

    private final TenantId tenantId;
    private final String deviceName;

}
