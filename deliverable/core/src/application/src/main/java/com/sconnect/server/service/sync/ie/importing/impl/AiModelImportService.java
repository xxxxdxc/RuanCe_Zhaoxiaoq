// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.ie.importing.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ai.AiModel;
import com.sconnect.server.common.data.id.AiModelId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.dao.ai.AiModelService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesImportCtx;

@Service
@ScCoreComponent
@RequiredArgsConstructor
class AiModelImportService extends BaseEntityImportService<AiModelId, AiModel, EntityExportData<AiModel>> {

    private final AiModelService aiModelService;

    @Override
    protected void setOwner(
            TenantId tenantId,
            AiModel model,
            BaseEntityImportService<AiModelId, AiModel, EntityExportData<AiModel>>.IdProvider idProvider
    ) {
        model.setTenantId(tenantId);
    }

    @Override
    protected AiModel prepare(
            EntitiesImportCtx ctx,
            AiModel model,
            AiModel oldModel,
            EntityExportData<AiModel> exportData,
            BaseEntityImportService<AiModelId, AiModel, EntityExportData<AiModel>>.IdProvider idProvider
    ) {
        return model;
    }

    @Override
    protected AiModel deepCopy(AiModel model) {
        return new AiModel(model);
    }

    @Override
    protected AiModel saveOrUpdate(
            EntitiesImportCtx ctx,
            AiModel model,
            EntityExportData<AiModel> exportData,
            BaseEntityImportService<AiModelId, AiModel, EntityExportData<AiModel>>.IdProvider idProvider,
            CompareResult compareResult
    ) {
        return aiModelService.save(model);
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.AI_MODEL;
    }

}
