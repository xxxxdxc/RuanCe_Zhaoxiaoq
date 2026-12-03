// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.service.validator;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.exception.DataValidationException;

@Component
public class DashboardDataValidator extends DataValidator<Dashboard> {

    @Autowired
    private TenantService tenantService;

    @Override
    protected void validateCreate(TenantId tenantId, Dashboard data) {
        validateMaxDashboardsPerTenant(tenantId);
    }

    public void validateMaxDashboardsPerTenant(TenantId tenantId) {
        validateNumberOfEntitiesPerTenant(tenantId, EntityType.DASHBOARD);
    }

    @Override
    protected void validateDataImpl(TenantId tenantId, Dashboard dashboard) {
        validateString("Dashboard title", dashboard.getTitle());
        if (dashboard.getTenantId() == null) {
            throw new DataValidationException("Dashboard should be assigned to tenant!");
        } else {
            if (!tenantService.tenantExists(dashboard.getTenantId())) {
                throw new DataValidationException("Dashboard is referencing to non-existent tenant!");
            }
        }
    }
}
