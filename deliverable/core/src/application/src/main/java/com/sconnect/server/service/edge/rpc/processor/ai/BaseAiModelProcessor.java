// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.processor.ai;

import com.datastax.oss.driver.api.core.uuid.Uuids;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.util.Pair;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.ai.AiModel;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.id.AiModelId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.msg.ScMsgType;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.gen.edge.v1.AiModelUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

import java.util.Optional;

@Slf4j
public abstract class BaseAiModelProcessor extends BaseEdgeProcessor {

    @Autowired
    private DataValidator<AiModel> aiModelValidator;

    protected Pair<Boolean, Boolean> saveOrUpdateAiModel(TenantId tenantId, AiModelId aiModelId, AiModelUpdateMsg aiModelUpdateMsg) {
        boolean isCreated = false;
        boolean isNameUpdated = false;
        try {
            AiModel aiModel = JacksonUtil.fromString(aiModelUpdateMsg.getEntity(), AiModel.class, true);
            if (aiModel == null) {
                throw new RuntimeException("[{" + tenantId + "}] aiModelUpdateMsg {" + aiModelUpdateMsg + " } cannot be converted to aiModel");
            }

            Optional<AiModel> aiModelById = edgeCtx.getAiModelService().findAiModelById(tenantId, aiModelId);
            if (aiModelById.isEmpty()) {
                aiModel.setCreatedTime(Uuids.unixTimestamp(aiModelId.getId()));
                isCreated = true;
                aiModel.setId(null);
            } else {
                aiModel.setId(aiModelId);
            }

            String aiModelName = aiModel.getName();
            Optional<AiModel> aiModelByName = edgeCtx.getAiModelService().findAiModelByTenantIdAndName(aiModel.getTenantId(), aiModelName);
            if (aiModelByName.isPresent() && !aiModelByName.get().getId().equals(aiModelId)) {
                aiModelName = aiModelName + "_" + StringUtils.randomAlphabetic(15);
                log.warn("[{}] aiModel with name {} already exists. Renaming aiModel name to {}",
                        tenantId, aiModel.getName(), aiModelByName.get().getName());
                isNameUpdated = true;
            }
            aiModel.setName(aiModelName);

            aiModelValidator.validate(aiModel, AiModel::getTenantId);

            if (isCreated) {
                aiModel.setId(aiModelId);
            }

            edgeCtx.getAiModelService().save(aiModel, false);
        } catch (Exception e) {
            log.error("[{}] Failed to process aiModel update msg [{}]", tenantId, aiModelUpdateMsg, e);
            throw e;
        }
        return Pair.of(isCreated, isNameUpdated);
    }

    protected void deleteAiModel(TenantId tenantId, Edge edge, AiModelId aiModelId) {
        Optional<AiModel> aiModel = edgeCtx.getAiModelService().findAiModelById(tenantId, aiModelId);
        if (aiModel.isPresent()) {
            edgeCtx.getAiModelService().deleteByTenantIdAndId(tenantId, aiModelId);
            pushEntityEventToRuleEngine(tenantId, edge, aiModel.get(), ScMsgType.ENTITY_DELETED);
        }
    }

}
