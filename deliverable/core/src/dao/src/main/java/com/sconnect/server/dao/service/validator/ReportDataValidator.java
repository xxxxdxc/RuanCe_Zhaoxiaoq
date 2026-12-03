// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.service.validator;

import lombok.AllArgsConstructor;
import org.apache.commons.io.FileUtils;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.report.Report;
import com.sconnect.server.common.data.tenant.profile.DefaultTenantProfileConfiguration;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.dao.tenant.ScTenantProfileCache;

@Component
@AllArgsConstructor
public class ReportDataValidator extends DataValidator<Report> {

    private final ScTenantProfileCache tenantProfileCache;

    public void validateReportSize(TenantId tenantId, byte[] data) {
        int dataSize = data.length;
        if (!tenantId.isSysTenantId()) {
            DefaultTenantProfileConfiguration profileConfiguration = tenantProfileCache.get(tenantId).getDefaultProfileConfiguration();
            long maxReportSize = profileConfiguration.getMaxReportSizeInBytes();
            if (maxReportSize > 0 && dataSize > maxReportSize) {
                throw new IllegalArgumentException("Report exceeds the maximum size of " + FileUtils.byteCountToDisplaySize(maxReportSize));
            }
        }
    }
}


