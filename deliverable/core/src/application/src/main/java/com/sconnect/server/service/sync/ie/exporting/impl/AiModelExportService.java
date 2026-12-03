// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.sync.ie.exporting.impl;

import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ai.AiModel;
import com.sconnect.server.common.data.id.AiModelId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.Set;

@Service
@ScCoreComponent
class AiModelExportService extends BaseEntityExportService<AiModelId, AiModel, EntityExportData<AiModel>> {

    @Override
    public Set<EntityType> getSupportedEntityTypes() {
        return Set.of(EntityType.AI_MODEL);
    }

}
