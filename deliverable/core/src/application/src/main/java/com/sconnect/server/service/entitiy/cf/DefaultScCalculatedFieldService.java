// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.cf;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.script.api.scexpression.ScExpressionCfArg;
import com.sconnect.script.api.scexpression.ScExpressionCfCtx;
import com.sconnect.script.api.scexpression.ScExpressionCfSingleValueArg;
import com.sconnect.script.api.scexpression.ScExpressionCfTsDoubleVal;
import com.sconnect.script.api.scexpression.ScExpressionCfTsRollingArg;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.cf.CalculatedFieldType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.cf.CalculatedFieldService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.cf.ctx.state.CalculatedFieldScExpressionScriptEngine;
import com.sconnect.server.service.entitiy.AbstractScEntityService;
import com.sconnect.server.service.entitiy.cf.CalculatedFieldReprocessingValidator.CfReprocessingValidationResult;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@ScCoreComponent
@Service
@Slf4j
@RequiredArgsConstructor
public class DefaultScCalculatedFieldService extends AbstractScEntityService implements ScCalculatedFieldService {

    private static final int TIMEOUT = 20;

    private final CalculatedFieldService calculatedFieldService;
    private final CalculatedFieldReprocessingValidator cfReprocessingValidator;

    @Autowired(required = false)
    private ScExpressionInvokeService scExpressionInvokeService;

    @Override
    public CalculatedField save(CalculatedField calculatedField, SecurityUser user) throws SconnectException {
        ActionType actionType = calculatedField.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        TenantId tenantId = calculatedField.getTenantId();
        try {
            if (ActionType.UPDATED.equals(actionType)) {
                CalculatedField existingCf = calculatedFieldService.findById(tenantId, calculatedField.getId());
                checkForEntityChange(existingCf, calculatedField);
            }
            checkEntity(tenantId, calculatedField.getEntityId(), calculatedField.getType());
            CalculatedField savedCalculatedField = checkNotNull(calculatedFieldService.save(calculatedField));
            logEntityActionService.logEntityAction(tenantId, savedCalculatedField.getId(), savedCalculatedField, actionType, user);
            return savedCalculatedField;
        } catch (SconnectException e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.CALCULATED_FIELD), calculatedField, actionType, user, e);
            throw e;
        }
    }

    @Override
    public CalculatedField findById(CalculatedFieldId calculatedFieldId, SecurityUser user) {
        return calculatedFieldService.findById(user.getTenantId(), calculatedFieldId);
    }

    @Override
    public PageData<CalculatedField> findByTenantIdAndEntityId(TenantId tenantId, EntityId entityId, CalculatedFieldType type, PageLink pageLink) {
        checkEntity(tenantId, entityId, type);
        return calculatedFieldService.findCalculatedFieldsByEntityId(tenantId, entityId, type, pageLink);
    }

    @Override
    @Transactional
    public void delete(CalculatedField calculatedField, User user) {
        ActionType actionType = ActionType.DELETED;
        TenantId tenantId = calculatedField.getTenantId();
        CalculatedFieldId calculatedFieldId = calculatedField.getId();
        try {
            calculatedFieldService.deleteCalculatedField(tenantId, calculatedFieldId);
            logEntityActionService.logEntityAction(tenantId, calculatedFieldId, calculatedField, actionType, user, calculatedFieldId.toString());
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.CALCULATED_FIELD), actionType, user, e, calculatedFieldId.toString());
            throw e;
        }
    }

    @Override
    public void delete(CalculatedFieldId calculatedFieldId, User user) {
        CalculatedField calculatedField = calculatedFieldService.findById(user.getTenantId(), calculatedFieldId);
        delete(calculatedField, user);
    }

    @Override
    public CfReprocessingValidationResult validateForReprocessing(CalculatedField calculatedField) {
        return cfReprocessingValidator.validate(calculatedField);
    }

    @Override
    public JsonNode executeTestScript(TenantId tenantId, JsonNode inputParams) {
        String expression = inputParams.get("expression").asText();
        Map<String, ScExpressionCfArg> arguments = Objects.requireNonNullElse(
                JacksonUtil.convertValue(inputParams.get("arguments"), new TypeReference<>() {}),
                Collections.emptyMap()
        );

        ArrayList<String> ctxAndArgNames = new ArrayList<>(arguments.size() + 1);
        ctxAndArgNames.add("ctx");
        ctxAndArgNames.addAll(arguments.keySet());

        String output = "";
        String errorText = "";

        CalculatedFieldScExpressionScriptEngine engine = null;
        try {
            if (scExpressionInvokeService == null) {
                throw new IllegalArgumentException("SC_EXPRESSION script engine is disabled!");
            }

            engine = new CalculatedFieldScExpressionScriptEngine(
                    tenantId,
                    scExpressionInvokeService,
                    expression,
                    ctxAndArgNames.toArray(String[]::new)
            );

            Object[] args = new Object[ctxAndArgNames.size()];
            args[0] = new ScExpressionCfCtx(arguments, getLatestTimestamp(arguments));
            for (int i = 1; i < ctxAndArgNames.size(); i++) {
                var arg = arguments.get(ctxAndArgNames.get(i));
                if (arg instanceof ScExpressionCfSingleValueArg svArg) {
                    args[i] = svArg.getValue();
                } else {
                    args[i] = arg;
                }
            }

            JsonNode json = engine.executeJsonAsync(args).get(TIMEOUT, TimeUnit.SECONDS);
            output = JacksonUtil.toString(json);
        } catch (Exception e) {
            log.error("Error evaluating expression", e);
            Throwable rootCause = ObjectUtils.firstNonNull(ExceptionUtils.getRootCause(e), e);
            errorText = ObjectUtils.firstNonNull(rootCause.getMessage(), e.getClass().getSimpleName());
        } finally {
            if (engine != null) {
                engine.destroy();
            }
        }
        return JacksonUtil.newObjectNode()
                .put("output", output)
                .put("error", errorText);
    }

    private static long getLatestTimestamp(Map<String, ScExpressionCfArg> arguments) {
        long lastUpdateTimestamp = -1;
        for (ScExpressionCfArg entry : arguments.values()) {
            if (entry instanceof ScExpressionCfSingleValueArg singleValueArg) {
                long ts = singleValueArg.getTs();
                lastUpdateTimestamp = Math.max(lastUpdateTimestamp, ts);
            } else if (entry instanceof ScExpressionCfTsRollingArg tsRollingArg) {
                long maxTs = tsRollingArg.getValues().stream().mapToLong(ScExpressionCfTsDoubleVal::getTs).max().orElse(-1);
                lastUpdateTimestamp = Math.max(lastUpdateTimestamp, maxTs);
            }
        }
        return lastUpdateTimestamp == -1 ? System.currentTimeMillis() : lastUpdateTimestamp;
    }

    private void checkForEntityChange(CalculatedField oldCalculatedField, CalculatedField newCalculatedField) {
        if (!oldCalculatedField.getEntityId().equals(newCalculatedField.getEntityId())) {
            throw new IllegalArgumentException("Changing the calculated field target entity after initialization is prohibited.");
        }
    }

    private void checkEntity(TenantId tenantId, EntityId entityId, CalculatedFieldType type) {
        EntityType entityType = entityId.getEntityType();
        Set<CalculatedFieldType> supportedTypes = CalculatedField.SUPPORTED_ENTITIES.get(entityType);
        if (supportedTypes == null || supportedTypes.isEmpty()) {
            throw new IllegalArgumentException("Entity type '" + entityType + "' does not support calculated fields");
        } else if (type != null && !supportedTypes.contains(type)) {
            throw new IllegalArgumentException("Entity type '" + entityType + "' does not support '" + type + "' calculated fields");
        } else if (entityService.fetchEntity(tenantId, entityId).isEmpty()) {
            throw new IllegalArgumentException(entityType.getNormalName() + " with id [" + entityId.getId() + "] does not exist.");
        }
    }

}
