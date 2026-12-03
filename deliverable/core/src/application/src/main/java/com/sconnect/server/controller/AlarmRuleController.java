// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.controller;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.EventInfo;
import com.sconnect.server.common.data.cf.AlarmRuleDefinition;
import com.sconnect.server.common.data.cf.AlarmRuleDefinitionInfo;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.cf.CalculatedFieldFilter;
import com.sconnect.server.common.data.cf.CalculatedFieldInfo;
import com.sconnect.server.common.data.cf.CalculatedFieldType;
import com.sconnect.server.common.data.event.EventType;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.config.annotations.ApiOperation;
import com.sconnect.server.dao.event.EventService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.cf.ScCalculatedFieldService;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.sconnect.server.controller.ControllerConstants.CF_TEXT_SEARCH_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.ENTITY_ID_PARAM_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.ENTITY_TYPE_PARAM_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.MARKDOWN_CODE_BLOCK_END;
import static com.sconnect.server.controller.ControllerConstants.MARKDOWN_CODE_BLOCK_START;
import static com.sconnect.server.controller.ControllerConstants.PAGE_NUMBER_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.PAGE_SIZE_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.SORT_ORDER_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.SORT_PROPERTY_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.TENANT_AUTHORITY_PARAGRAPH;
import static com.sconnect.server.controller.ControllerConstants.UUID_WIKI_LINK;

@RestController
@ScCoreComponent
@RequestMapping("/api")
@RequiredArgsConstructor
public class AlarmRuleController extends BaseController {

    private final ScCalculatedFieldService scCalculatedFieldService;
    private final EventService eventService;

    public static final String ALARM_RULE_ID = "alarmRuleId";

    private static final String TEST_SCRIPT_EXPRESSION =
            "Execute the alarm rule SC_EXPRESSION condition expression and return the result. " +
            "Alarm rule expressions must return a boolean value. The format of request: \n\n"
            + MARKDOWN_CODE_BLOCK_START
            + "{\n" +
            "  \"expression\": \"return temperature > 50;\",\n" +
            "  \"arguments\": {\n" +
            "    \"temperature\": { \"type\": \"SINGLE_VALUE\", \"ts\": 1739776478057, \"value\": 55 }\n" +
            "  }\n" +
            "}"
            + MARKDOWN_CODE_BLOCK_END
            + "\n\n Expected result JSON contains \"output\" and \"error\".";

    @ApiOperation(value = "Create Or Update Alarm Rule (saveAlarmRule)",
            notes = "Creates or Updates the Alarm Rule. When creating alarm rule, platform generates Alarm Rule Id as " + UUID_WIKI_LINK +
                    "The newly created Alarm Rule Id will be present in the response. " +
                    "Specify existing Alarm Rule Id to update the alarm rule. " +
                    "Referencing non-existing Alarm Rule Id will cause 'Not Found' error. " +
                    "Remove 'id', 'tenantId' from the request body example (below) to create new Alarm Rule entity. "
                    + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/alarm/rule")
    public AlarmRuleDefinition saveAlarmRule(@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "A JSON value representing the alarm rule.")
                                             @RequestBody AlarmRuleDefinition alarmRuleDefinition) throws Exception {
        alarmRuleDefinition.setTenantId(getTenantId());
        checkEntityId(alarmRuleDefinition.getEntityId(), Operation.WRITE_CALCULATED_FIELD);
        if (alarmRuleDefinition.getId() != null) {
            checkAlarmRule(alarmRuleDefinition.getId());
        }
        CalculatedField calculatedField = alarmRuleDefinition.toCalculatedField();
        checkReferencedEntities(calculatedField.getConfiguration());
        CalculatedField saved = scCalculatedFieldService.save(calculatedField, getCurrentUser());
        return AlarmRuleDefinition.fromCalculatedField(saved);
    }

    @ApiOperation(value = "Get Alarm Rule (getAlarmRuleById)",
            notes = "Fetch the Alarm Rule object based on the provided Alarm Rule Id." + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/alarm/rule/{alarmRuleId}")
    public AlarmRuleDefinition getAlarmRuleById(@Parameter @PathVariable(ALARM_RULE_ID) String strAlarmRuleId) throws SconnectException {
        checkParameter(ALARM_RULE_ID, strAlarmRuleId);
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(toUUID(strAlarmRuleId));
        CalculatedField calculatedField = checkAlarmRule(calculatedFieldId);
        checkEntityId(calculatedField.getEntityId(), Operation.READ_CALCULATED_FIELD);
        return AlarmRuleDefinition.fromCalculatedField(calculatedField);
    }

    @ApiOperation(value = "Get Alarm Rules by Entity Id (getAlarmRulesByEntityId)",
            notes = "Fetch the Alarm Rules based on the provided Entity Id." + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/alarm/rules/{entityType}/{entityId}")
    public PageData<AlarmRuleDefinition> getAlarmRulesByEntityId(
            @Parameter(description = ENTITY_TYPE_PARAM_DESCRIPTION, required = true, schema = @Schema(defaultValue = "DEVICE")) @PathVariable("entityType") String entityType,
            @Parameter(description = ENTITY_ID_PARAM_DESCRIPTION, required = true) @PathVariable("entityId") String entityIdStr,
            @Parameter(description = PAGE_SIZE_DESCRIPTION, required = true) @RequestParam int pageSize,
            @Parameter(description = PAGE_NUMBER_DESCRIPTION, required = true) @RequestParam int page,
            @Parameter(description = CF_TEXT_SEARCH_DESCRIPTION) @RequestParam(required = false) String textSearch,
            @Parameter(description = SORT_PROPERTY_DESCRIPTION, schema = @Schema(allowableValues = {"createdTime", "name"})) @RequestParam(required = false) String sortProperty,
            @Parameter(description = SORT_ORDER_DESCRIPTION, schema = @Schema(allowableValues = {"ASC", "DESC"})) @RequestParam(required = false) String sortOrder) throws SconnectException {
        PageLink pageLink = createPageLink(pageSize, page, textSearch, sortProperty, sortOrder);
        checkParameter("entityId", entityIdStr);
        EntityId entityId = EntityIdFactory.getByTypeAndUuid(entityType, entityIdStr);
        checkEntityId(entityId, Operation.READ_CALCULATED_FIELD);
        PageData<CalculatedField> result = checkNotNull(scCalculatedFieldService.findByTenantIdAndEntityId(getTenantId(), entityId, CalculatedFieldType.ALARM, pageLink));
        return result.mapData(AlarmRuleDefinition::fromCalculatedField);
    }

    @ApiOperation(value = "Get alarm rules (getAlarmRules)",
            notes = "Fetch tenant alarm rules based on the filter." + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/alarm/rules")
    public PageData<AlarmRuleDefinitionInfo> getAlarmRules(@Parameter(description = PAGE_SIZE_DESCRIPTION, required = true)
                                                           @RequestParam int pageSize,
                                                           @Parameter(description = PAGE_NUMBER_DESCRIPTION, required = true)
                                                           @RequestParam int page,
                                                           @Parameter(description = "Entity type filter. If not specified, alarm rules for all supported entity types will be returned.")
                                                           @RequestParam(required = false) EntityType entityType,
                                                           @Parameter(description = "Entities filter. If not specified, alarm rules for entity type filter will be returned.")
                                                           @RequestParam(required = false) Set<UUID> entities,
                                                           @Parameter(description = CF_TEXT_SEARCH_DESCRIPTION)
                                                           @RequestParam(required = false) String textSearch,
                                                           @Parameter(description = SORT_PROPERTY_DESCRIPTION, schema = @Schema(allowableValues = {"createdTime", "name"}))
                                                           @RequestParam(required = false) String sortProperty,
                                                           @Parameter(description = SORT_ORDER_DESCRIPTION, schema = @Schema(allowableValues = {"ASC", "DESC"}))
                                                           @RequestParam(required = false) String sortOrder) throws SconnectException {
        PageLink pageLink = createPageLink(pageSize, page, textSearch, sortProperty, sortOrder);
        SecurityUser user = getCurrentUser();

        Set<EntityType> entityTypes;
        if (entityType == null) {
            entityTypes = CalculatedField.SUPPORTED_ENTITIES.entrySet().stream()
                    .filter(entry -> entry.getValue().contains(CalculatedFieldType.ALARM))
                    .map(Map.Entry::getKey)
                    .filter(t -> {
                        try {
                            return accessControlService.hasPermission(user, Resource.resourceFromEntityType(t), Operation.READ_CALCULATED_FIELD);
                        } catch (SconnectException e) {
                            return false;
                        }
                    })
                    .collect(Collectors.toSet());
        } else {
            accessControlService.checkPermission(user, Resource.resourceFromEntityType(entityType), Operation.READ_CALCULATED_FIELD);
            entityTypes = EnumSet.of(entityType);
        }

        CalculatedFieldFilter filter = CalculatedFieldFilter.builder()
                .types(EnumSet.of(CalculatedFieldType.ALARM))
                .entityTypes(entityTypes)
                .entityIds(entities)
                .build();
        PageData<CalculatedFieldInfo> result = calculatedFieldService.findCalculatedFieldsByTenantIdAndFilter(user.getTenantId(), filter, pageLink);
        return result.mapData(AlarmRuleDefinitionInfo::fromCalculatedFieldInfo);
    }

    @ApiOperation(value = "Get alarm rule names (getAlarmRuleNames)",
            notes = "Fetch the list of alarm rule names." + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/alarm/rules/names")
    public PageData<String> getAlarmRuleNames(@Parameter(description = PAGE_SIZE_DESCRIPTION, required = true)
                                              @RequestParam int pageSize,
                                              @Parameter(description = PAGE_NUMBER_DESCRIPTION, required = true)
                                              @RequestParam int page,
                                              @Parameter(description = CF_TEXT_SEARCH_DESCRIPTION)
                                              @RequestParam(required = false) String textSearch,
                                              @Parameter(description = SORT_ORDER_DESCRIPTION, schema = @Schema(allowableValues = {"ASC", "DESC"}))
                                              @RequestParam(required = false) String sortOrder) throws SconnectException {
        PageLink pageLink = createPageLink(pageSize, page, textSearch, "name", sortOrder);
        return calculatedFieldService.findCalculatedFieldNamesByTenantIdAndType(getTenantId(), CalculatedFieldType.ALARM, pageLink);
    }

    @ApiOperation(value = "Delete Alarm Rule (deleteAlarmRule)",
            notes = "Deletes the alarm rule. Referencing non-existing Alarm Rule Id will cause an error." + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @DeleteMapping("/alarm/rule/{alarmRuleId}")
    @ResponseStatus(HttpStatus.OK)
    public void deleteAlarmRule(@PathVariable(ALARM_RULE_ID) String strAlarmRuleId) throws Exception {
        checkParameter(ALARM_RULE_ID, strAlarmRuleId);
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(toUUID(strAlarmRuleId));
        CalculatedField calculatedField = checkAlarmRule(calculatedFieldId);
        checkEntityId(calculatedField.getEntityId(), Operation.WRITE_CALCULATED_FIELD);
        scCalculatedFieldService.delete(calculatedField, getCurrentUser());
    }

    @ApiOperation(value = "Get latest alarm rule debug event (getLatestAlarmRuleDebugEvent)",
            notes = "Gets latest alarm rule debug event for specified alarm rule id. " +
                    "Referencing non-existing alarm rule id will cause an error. " + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/alarm/rule/{alarmRuleId}/debug")
    public JsonNode getLatestAlarmRuleDebugEvent(@Parameter @PathVariable(ALARM_RULE_ID) String strAlarmRuleId) throws SconnectException {
        checkParameter(ALARM_RULE_ID, strAlarmRuleId);
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(toUUID(strAlarmRuleId));
        CalculatedField calculatedField = checkAlarmRule(calculatedFieldId);
        checkEntityId(calculatedField.getEntityId(), Operation.READ_CALCULATED_FIELD);
        TenantId tenantId = getCurrentUser().getTenantId();
        return Optional.ofNullable(eventService.findLatestEvents(tenantId, calculatedFieldId, EventType.DEBUG_CALCULATED_FIELD, 1))
                .flatMap(events -> events.stream().map(EventInfo::getBody).findFirst())
                .orElse(null);
    }

    @ApiOperation(value = "Test alarm rule SC_EXPRESSION expression (testAlarmRuleScript)",
            notes = TEST_SCRIPT_EXPRESSION + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/alarm/rule/testScript")
    public JsonNode testAlarmRuleScript(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Test alarm rule SC_EXPRESSION condition expression. The expression must return a boolean value.")
            @RequestBody JsonNode inputParams) throws SconnectException {
        checkParameter("expression", inputParams.has("expression") ? inputParams.get("expression").asText() : null);
        return scCalculatedFieldService.executeTestScript(getTenantId(), inputParams);
    }

    private CalculatedField checkAlarmRule(CalculatedFieldId calculatedFieldId) throws SconnectException {
        CalculatedField calculatedField = scCalculatedFieldService.findById(calculatedFieldId, getCurrentUser());
        checkNotNull(calculatedField);
        if (calculatedField.getType() != CalculatedFieldType.ALARM) {
            throw new SconnectException("Alarm rule not found", SconnectErrorCode.ITEM_NOT_FOUND);
        }
        return calculatedField;
    }

}
