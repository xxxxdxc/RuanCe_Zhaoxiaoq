// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.tenant.profile;

import jakarta.validation.constraints.NotNull;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.User;

public interface ScTenantProfileService {

    TenantProfile save(TenantId tenantId, TenantProfile tenantProfile, TenantProfile oldTenantProfile, User user) throws SconnectException;

    void delete(TenantId tenantId, @NotNull TenantProfile tenantProfile, User user) throws SconnectException;

    TenantProfile setDefaultTenantProfile(TenantId tenantId, @NotNull TenantProfile tenantProfile, User user) throws SconnectException;
}
