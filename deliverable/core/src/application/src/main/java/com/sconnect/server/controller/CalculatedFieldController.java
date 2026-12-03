// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.controller;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.Hidden;
import com.google.common.util.concurrent.ListenableFuture;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.DeferredResult;
import com.sconnect.rule.engine.api.JobManager;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.EventInfo;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.cf.CalculatedFieldFilter;
import com.sconnect.server.common.data.cf.CalculatedFieldInfo;
import com.sconnect.server.common.data.cf.CalculatedFieldType;
import com.sconnect.server.common.data.cf.configuration.CalculatedFieldConfiguration;
import com.sconnect.server.common.data.event.EventType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.CfReprocessingJobConfiguration;
import com.sconnect.server.common.data.job.Job;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.msg.queue.ScCallback;
import com.sconnect.server.config.annotations.ApiOperation;
import com.sconnect.server.dao.event.EventService;
import com.sconnect.server.dao.job.JobService;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.cf.CalculatedFieldReprocessingValidator.CfReprocessingValidationResult;
import com.sconnect.server.service.entitiy.cf.ScCalculatedFieldService;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.EnumSet;
import java.util.HashSet;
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
import static com.sconnect.server.controller.ControllerConstants.TENANT_OR_CUSTOMER_AUTHORITY_PARAGRAPH;
import static com.sconnect.server.controller.ControllerConstants.UUID_WIKI_LINK;

@RestController
@ScCoreComponent
@RequestMapping("/api")
@RequiredArgsConstructor
public class CalculatedFieldController extends BaseController {

    private final ScCalculatedFieldService scCalculatedFieldService;
    private final EventService eventService;
    private final JobManager jobManager;
    private final JobService jobService;

    public static final String CALCULATED_FIELD_ID = "calculatedFieldId";

    private static final String TEST_SCRIPT_EXPRESSION =
            "Execute the Script expression and return the result. The format of request: \n\n"
            + MARKDOWN_CODE_BLOCK_START
            + "{\n" +
            "  \"expression\": \"var temp = 0; foreach(element: temperature.values) {temp += element.value;} var avgTemperature = temp / temperature.values.size(); var adjustedTemperature = avgTemperature + 0.1 * humidity.value; return {\\\"adjustedTemperature\\\": adjustedTemperature};\",\n" +
            "  \"arguments\": {\n" +
            "    \"temperature\": {\n" +
            "      \"type\": \"TS_ROLLING\",\n" +
            "      \"timeWindow\": {\n" +
            "        \"startTs\": 1739775630002,\n" +
            "        \"endTs\": 65432211,\n" +
            "        \"limit\": 5\n" +
            "      },\n" +
            "      \"values\": [\n" +
            "        { \"ts\": 1739775639851, \"value\": 23 },\n" +
            "        { \"ts\": 1739775664561, \"value\": 43 },\n" +
            "        { \"ts\": 1739775713079, \"value\": 15 },\n" +
            "        { \"ts\": 1739775999522, \"value\": 34 },\n" +
            "        { \"ts\": 1739776228452, \"value\": 22 }\n" +
            "      ]\n" +
            "    },\n" +
            "    \"humidity\": { \"type\": \"SINGLE_VALUE\", \"ts\": 1739776478057, \"value\": 23 }\n" +
            "  }\n" +
            "}"
            + MARKDOWN_CODE_BLOCK_END
            + "\n\n Expected result JSON contains \"output\" and \"error\".";

    @ApiOperation(value = "Create Or Update Calculated Field (saveCalculatedField)",
            notes = "Creates or Updates the Calculated Field. When creating calculated field, platform generates Calculated Field Id as " + UUID_WIKI_LINK +
                    "The newly created Calculated Field Id will be present in the response. " +
                    "Specify existing Calculated Field Id to update the calculated field. " +
                    "Referencing non-existing Calculated Field Id will cause 'Not Found' error. " +
                    "Remove 'id', 'tenantId' from the request body example (below) to create new Calculated Field entity. "
                    + TENANT_OR_CUSTOMER_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN')")
    @PostMapping("/calculatedField")
    public CalculatedField saveCalculatedField(@io.swagger.v3.oas.annotations.parameters.RequestBody(description = "A JSON value representing the calculated field.")
                                               @RequestBody CalculatedField calculatedField) throws Exception {
        calculatedField.setTenantId(getTenantId());
        checkEntityId(calculatedField.getEntityId(), Operation.WRITE_CALCULATED_FIELD);
        checkReferencedEntities(calculatedField.getConfiguration());
        return scCalculatedFieldService.save(calculatedField, getCurrentUser());
    }

    @ApiOperation(value = "Get Calculated Field (getCalculatedFieldById)",
            notes = "Fetch the Calculated Field object based on the provided Calculated Field Id."
    )
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN')")
    @GetMapping("/calculatedField/{calculatedFieldId}")
    public CalculatedField getCalculatedFieldById(@Parameter @PathVariable(CALCULATED_FIELD_ID) String strCalculatedFieldId) throws SconnectException {
        checkParameter(CALCULATED_FIELD_ID, strCalculatedFieldId);
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(toUUID(strCalculatedFieldId));
        CalculatedField calculatedField = scCalculatedFieldService.findById(calculatedFieldId, getCurrentUser());
        checkNotNull(calculatedField);
        checkEntityId(calculatedField.getEntityId(), Operation.READ_CALCULATED_FIELD);
        return calculatedField;
    }

    @Hidden
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/{entityType}/{entityId}/calculatedFields", params = {"pageSize", "page"})
    public PageData<CalculatedField> getCalculatedFieldsByEntityIdV1(@PathVariable("entityType") String entityType,
                                                                     @PathVariable("entityId") String entityIdStr,
                                                                     @RequestParam int pageSize,
                                                                     @RequestParam int page,
                                                                     @RequestParam(required = false) CalculatedFieldType type,
                                                                     @RequestParam(required = false) String textSearch,
                                                                     @RequestParam(required = false) String sortProperty,
                                                                     @RequestParam(required = false) String sortOrder) throws SconnectException {
        PageLink pageLink = createPageLink(pageSize, page, textSearch, sortProperty, sortOrder);
        checkParameter("entityId", entityIdStr);
        EntityId entityId = EntityIdFactory.getByTypeAndUuid(entityType, entityIdStr);
        checkEntityId(entityId, Operation.READ_CALCULATED_FIELD);
        return checkNotNull(scCalculatedFieldService.findByTenantIdAndEntityId(getTenantId(), entityId, type, pageLink));
    }

    @ApiOperation(value = "Get Calculated Fields by Entity Id (getCalculatedFieldsByEntityId)",
            notes = "Fetch the Calculated Fields based on the provided Entity Id."
    )
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/calculatedField/{entityType}/{entityId}")
    public PageData<CalculatedField> getCalculatedFieldsByEntityId(
            @Parameter(description = ENTITY_TYPE_PARAM_DESCRIPTION, required = true, schema = @Schema(defaultValue = "DEVICE")) @PathVariable("entityType") String entityType,
            @Parameter(description = ENTITY_ID_PARAM_DESCRIPTION, required = true) @PathVariable("entityId") String entityIdStr,
            @Parameter(description = PAGE_SIZE_DESCRIPTION, required = true) @RequestParam int pageSize,
            @Parameter(description = PAGE_NUMBER_DESCRIPTION, required = true) @RequestParam int page,
            @Parameter(description = "Calculated field type. If not specified, all types will be returned.")
            @RequestParam(required = false) CalculatedFieldType type,
            @Parameter(description = CF_TEXT_SEARCH_DESCRIPTION) @RequestParam(required = false) String textSearch,
            @Parameter(description = SORT_PROPERTY_DESCRIPTION, schema = @Schema(allowableValues = {"createdTime", "name"})) @RequestParam(required = false) String sortProperty,
            @Parameter(description = SORT_ORDER_DESCRIPTION, schema = @Schema(allowableValues = {"ASC", "DESC"})) @RequestParam(required = false) String sortOrder) throws SconnectException {
        return getCalculatedFieldsByEntityIdV1(entityType, entityIdStr, pageSize, page, type, textSearch, sortProperty, sortOrder);
    }

    @ApiOperation(value = "Get calculated fields (getCalculatedFields)",
            notes = "Fetch tenant calculated fields based on the filter.")
    @Parameters({
            @Parameter(name = "name", description = "Repeatable name query parameter", in = ParameterIn.QUERY, required = false, array = @ArraySchema(schema = @Schema(type = "string")))
    })
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/calculatedFields")
    public PageData<CalculatedFieldInfo> getCalculatedFields(@Parameter(description = PAGE_SIZE_DESCRIPTION, required = true)
                                                             @RequestParam int pageSize,
                                                             @Parameter(description = PAGE_NUMBER_DESCRIPTION, required = true)
                                                             @RequestParam int page,
                                                             @Parameter(description = "Calculated field types filter.")
                                                             @RequestParam(required = false) Set<CalculatedFieldType> types,
                                                             @Parameter(description = "Entity type filter. If not specified, calculated fields for all supported entity types will be returned.")
                                                             @RequestParam(required = false) EntityType entityType,
                                                             @Parameter(description = "Entities filter. If not specified, calculated fields for entity type filter will be returned.")
                                                             @RequestParam(required = false) Set<UUID> entities,
                                                             @Parameter(description = CF_TEXT_SEARCH_DESCRIPTION)
                                                             @RequestParam(required = false) String textSearch,
                                                             @Parameter(description = SORT_PROPERTY_DESCRIPTION, schema = @Schema(allowableValues = {"createdTime", "name"}))
                                                             @RequestParam(required = false) String sortProperty,
                                                             @Parameter(description = SORT_ORDER_DESCRIPTION, schema = @Schema(allowableValues = {"ASC", "DESC"}))
                                                             @RequestParam(required = false) String sortOrder,
                                                             @Parameter(hidden = true)
                                                             @RequestParam MultiValueMap<String, String> params) throws SconnectException {
        PageLink pageLink = createPageLink(pageSize, page, textSearch, sortProperty, sortOrder);
        SecurityUser user = getCurrentUser();

        if (CollectionUtils.isEmpty(types)) {
            types = EnumSet.allOf(CalculatedFieldType.class);
            types.remove(CalculatedFieldType.ALARM);
        }

        Set<EntityType> entityTypes;
        if (entityType == null) {
            Set<CalculatedFieldType> finalTypes = types;
            entityTypes = CalculatedField.SUPPORTED_ENTITIES.entrySet().stream()
                    .filter(entry -> CollectionUtils.containsAny(entry.getValue(), finalTypes))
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
                .types(types)
                .entityTypes(entityTypes)
                .entityIds(entities)
                .names(Optional.ofNullable(params.get("name")).map(HashSet::new).orElse(null))
                .build();
        return calculatedFieldService.findCalculatedFieldsByTenantIdAndFilter(user.getTenantId(), filter, pageLink);
    }

    @ApiOperation(value = "Get calculated field names (getCalculatedFieldNames)",
            notes = "Fetch the list of calculated field names for specified type.")
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/calculatedFields/names")
    public PageData<String> getCalculatedFieldNames(@Parameter(description = "Calculated field type filter.")
                                                    @RequestParam CalculatedFieldType type,
                                                    @Parameter(description = PAGE_SIZE_DESCRIPTION, required = true)
                                                    @RequestParam int pageSize,
                                                    @Parameter(description = PAGE_NUMBER_DESCRIPTION, required = true)
                                                    @RequestParam int page,
                                                    @Parameter(description = CF_TEXT_SEARCH_DESCRIPTION)
                                                    @RequestParam(required = false) String textSearch,
                                                    @Parameter(description = SORT_ORDER_DESCRIPTION, schema = @Schema(allowableValues = {"ASC", "DESC"}))
                                                    @RequestParam(required = false) String sortOrder) throws SconnectException {
        PageLink pageLink = createPageLink(pageSize, page, textSearch, "name", sortOrder);
        return calculatedFieldService.findCalculatedFieldNamesByTenantIdAndType(getTenantId(), type, pageLink);
    }

    @ApiOperation(value = "Delete Calculated Field (deleteCalculatedField)",
            notes = "Deletes the calculated field. Referencing non-existing Calculated Field Id will cause an error." + TENANT_OR_CUSTOMER_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @DeleteMapping("/calculatedField/{calculatedFieldId}")
    @ResponseStatus(HttpStatus.OK)
    public void deleteCalculatedField(@PathVariable(CALCULATED_FIELD_ID) String strCalculatedFieldId) throws Exception {
        checkParameter(CALCULATED_FIELD_ID, strCalculatedFieldId);
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(toUUID(strCalculatedFieldId));
        CalculatedField calculatedField = scCalculatedFieldService.findById(calculatedFieldId, getCurrentUser());
        checkEntityId(calculatedField.getEntityId(), Operation.WRITE_CALCULATED_FIELD);
        scCalculatedFieldService.delete(calculatedField, getCurrentUser());
    }

    @ApiOperation(value = "Get latest calculated field debug event (getLatestCalculatedFieldDebugEvent)",
            notes = "Gets latest calculated field debug event for specified calculated field id. " +
                    "Referencing non-existing calculated field id will cause an error. " + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN')")
    @GetMapping("/calculatedField/{calculatedFieldId}/debug")
    public JsonNode getLatestCalculatedFieldDebugEvent(@Parameter @PathVariable(CALCULATED_FIELD_ID) String strCalculatedFieldId) throws SconnectException {
        checkParameter(CALCULATED_FIELD_ID, strCalculatedFieldId);
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(toUUID(strCalculatedFieldId));
        CalculatedField calculatedField = scCalculatedFieldService.findById(calculatedFieldId, getCurrentUser());
        checkEntityId(calculatedField.getEntityId(), Operation.READ_CALCULATED_FIELD);
        TenantId tenantId = getCurrentUser().getTenantId();
        return Optional.ofNullable(eventService.findLatestEvents(tenantId, calculatedFieldId, EventType.DEBUG_CALCULATED_FIELD, 1))
                .flatMap(events -> events.stream().map(EventInfo::getBody).findFirst())
                .orElse(null);
    }

    @ApiOperation(value = "Test Script expression",
            notes = TEST_SCRIPT_EXPRESSION + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/calculatedField/testScript")
    public JsonNode testCalculatedFieldScript(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Test calculated field SC_EXPRESSION expression.")
            @RequestBody JsonNode inputParams) throws SconnectException {
        checkParameter("expression", inputParams.has("expression") ? inputParams.get("expression").asText() : null);
        return scCalculatedFieldService.executeTestScript(getTenantId(), inputParams);
    }

    @ApiOperation(value = "Reprocess Calculated Field (reprocessCalculatedField)",
            notes = "Reprocesses the calculated field." + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/calculatedField/{calculatedFieldId}/reprocess", params = {"startTs", "endTs"})
    public Job reprocessCalculatedField(@PathVariable(CALCULATED_FIELD_ID) String strCalculatedFieldId,
                                        @RequestParam(name = "startTs") Long startTs,
                                        @RequestParam(name = "endTs") Long endTs) throws Exception {
        return submitReprocessingJob(strCalculatedFieldId, startTs, endTs, null).get();
    }

    @ApiOperation(value = "Reprocess Calculated Field and wait for completion (reprocessCalculatedFieldAndWait)",
            notes = "Reprocesses the calculated field and waits until the job completes or fails." + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/calculatedField/{calculatedFieldId}/reprocessAndWait", params = {"startTs", "endTs"})
    public DeferredResult<Void> reprocessCalculatedFieldAndWait(@PathVariable(CALCULATED_FIELD_ID) String strCalculatedFieldId,
                                                                @RequestParam(name = "startTs") Long startTs,
                                                                @RequestParam(name = "endTs") Long endTs) throws Exception {
        DeferredResult<Void> result = new DeferredResult<>();
        submitReprocessingJob(strCalculatedFieldId, startTs, endTs, new ScCallback() {
            @Override
            public void onSuccess() {
                result.setResult(null);
            }

            @Override
            public void onFailure(Throwable t) {
                result.setErrorResult(t);
            }
        });
        return result;
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/calculatedField/{calculatedFieldId}/reprocess/job")
    public Job getLastCalculatedFieldReprocessingJob(@PathVariable(CALCULATED_FIELD_ID) UUID id) throws SconnectException {
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(id);
        CalculatedField calculatedField = scCalculatedFieldService.findById(calculatedFieldId, getCurrentUser());
        checkNotNull(calculatedField);
        EntityId entityId = calculatedField.getEntityId();
        checkEntityId(entityId, Operation.READ_CALCULATED_FIELD);
        return jobService.findLatestJobByKey(calculatedField.getTenantId(), calculatedField.getId().toString());
    }

    @ApiOperation(value = "Validate reprocessing capability of a calculated field (validateCalculatedFieldReprocessing)",
            notes = "Checks whether the specified calculated field can be reprocessed. Returns a validation result indicating if reprocessing is allowed and, if not, provides a reason. " + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/calculatedField/{calculatedFieldId}/reprocess/validate")
    public CfReprocessingValidationResult validateCalculatedFieldReprocessing(@PathVariable(CALCULATED_FIELD_ID) String strCalculatedFieldId) throws SconnectException {
        checkParameter(CALCULATED_FIELD_ID, strCalculatedFieldId);
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(toUUID(strCalculatedFieldId));
        CalculatedField calculatedField = scCalculatedFieldService.findById(calculatedFieldId, getCurrentUser());
        checkNotNull(calculatedField);
        EntityId entityId = calculatedField.getEntityId();
        checkEntityId(entityId, Operation.READ_CALCULATED_FIELD);
        return scCalculatedFieldService.validateForReprocessing(calculatedField);
    }

    private ListenableFuture<Job> submitReprocessingJob(String strCalculatedFieldId, Long startTs, Long endTs, ScCallback finishCallback) throws Exception {
        checkParameter(CALCULATED_FIELD_ID, strCalculatedFieldId);
        CalculatedFieldId calculatedFieldId = new CalculatedFieldId(toUUID(strCalculatedFieldId));
        CalculatedField calculatedField = scCalculatedFieldService.findById(calculatedFieldId, getCurrentUser());
        checkNotNull(calculatedField);
        EntityId entityId = calculatedField.getEntityId();
        checkEntityId(entityId, Operation.READ_CALCULATED_FIELD);

        CfReprocessingValidationResult validationResult = scCalculatedFieldService.validateForReprocessing(calculatedField);
        if (!validationResult.isValid()) {
            throw new IllegalArgumentException(validationResult.message());
        }

        Job job = Job.builder()
                .tenantId(calculatedField.getTenantId())
                .type(JobType.CF_REPROCESSING)
                .key(calculatedField.getId().toString())
                .entityId(entityId)
                .configuration(CfReprocessingJobConfiguration.builder()
                        .calculatedFieldId(calculatedField.getId())
                        .calculatedFieldName(calculatedField.getName())
                        .startTs(startTs)
                        .endTs(endTs)
                        .build())
                .build();
        return jobManager.submitJob(job, finishCallback);
    }

}
