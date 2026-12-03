// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.sync.ie.importing.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.converter.Converter;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.dao.converter.ConverterService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesImportCtx;

@Service
@ScCoreComponent
@RequiredArgsConstructor
public class ConverterImportService extends BaseEntityImportService<ConverterId, Converter, EntityExportData<Converter>> {

    private final ConverterService converterService;

    @Override
    protected void setOwner(TenantId tenantId, Converter converter, IdProvider idProvider) {
        converter.setTenantId(tenantId);
    }

    @Override
    protected Converter prepare(EntitiesImportCtx ctx, Converter entity, Converter oldEntity, EntityExportData<Converter> exportData, IdProvider idProvider) {
        return entity;
    }

    @Override
    protected Converter deepCopy(Converter converter) {
        return new Converter(converter);
    }

    @Override
    protected Converter saveOrUpdate(EntitiesImportCtx ctx, Converter entity, EntityExportData<Converter> exportData, IdProvider idProvider, CompareResult compareResult) {
        return converterService.saveConverter(entity);
    }

    @Override
    protected void onEntitySaved(User user, Converter savedConverter, Converter oldConverter) throws SconnectException {
        super.onEntitySaved(user, savedConverter, oldConverter);
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.CONVERTER;
    }

}
