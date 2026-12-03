// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.profile;

import lombok.Data;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.id.TenantId;

import java.util.Set;

@Data
public class TenantProfileUpdateResult {

    private final TenantProfile profile;
    private final Set<TenantId> affectedTenants;

}
