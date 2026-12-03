// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.service.converter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.service.converter.ConverterLookupService;
import com.sconnect.server.service.integration.IntegrationConfigurationService;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScIntegrationExecutorConverterLookupService implements ConverterLookupService {

    private final IntegrationConfigurationService configurationService;

    @Override
    public Converter findConverterById(TenantId tenantId, ConverterId converterId) {
        try {
            return configurationService.getConverter(tenantId, converterId);
        } catch (Exception e) {
            log.warn("[{}][{}] Failed to fetch the converter due to {}", tenantId, converterId, e);
            throw new RuntimeException("Failed to fetch the converter", e);
        }
    }
}
