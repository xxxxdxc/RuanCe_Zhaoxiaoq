// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.converter;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.converter.ConverterService;
import com.sconnect.server.queue.util.ScCoreComponent;

@ScCoreComponent
@Service
@RequiredArgsConstructor
public class ScCoreConverterLookupService implements ConverterLookupService {

    private final ConverterService converterService;

    @Override
    public Converter findConverterById(TenantId tenantId, ConverterId converterId) {
        return converterService.findConverterById(tenantId, converterId);
    }

}
