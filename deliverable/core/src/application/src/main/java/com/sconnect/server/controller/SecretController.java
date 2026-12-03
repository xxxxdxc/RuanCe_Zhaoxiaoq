// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.common.data.ScSecretDeleteResult;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.SecretId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.common.data.secret.SecretInfo;
import com.sconnect.server.config.annotations.ApiOperation;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.secret.ScSecretService;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.sconnect.server.controller.ControllerConstants.NEW_LINE;
import static com.sconnect.server.controller.ControllerConstants.PAGE_DATA_PARAMETERS;
import static com.sconnect.server.controller.ControllerConstants.PAGE_NUMBER_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.PAGE_SIZE_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.SECRET_TEXT_SEARCH_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.SORT_ORDER_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.SORT_PROPERTY_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.TENANT_AUTHORITY_PARAGRAPH;
import static com.sconnect.server.controller.ControllerConstants.UUID_WIKI_LINK;

@Slf4j
@RestController
@ScCoreComponent
@RequestMapping("/api")
@RequiredArgsConstructor
public class SecretController extends BaseController {

    private final ScSecretService scSecretService;

    @ApiOperation(value = "Save or Update Secret (saveSecret)",
            notes = "Create or update the Secret. When creating secret, platform generates Secret Id as " + UUID_WIKI_LINK +
                    "The newly created Secret Id will be present in the response. " +
                    "Specify existing Secret Id to update the secret. Secret name is not updatable, only value could be changed. " +
                    "Referencing non-existing Secret Id will cause 'Not Found' error." + NEW_LINE +
                    "Secret name is unique in the scope of tenant.")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN')")
    @PostMapping(value = "/secret")
    public SecretInfo saveSecret(
            @Parameter(description = "A JSON value representing the Secret.", required = true)
            @RequestBody @Valid Secret secret) throws Exception {
        secret.setTenantId(getTenantId());
        checkEntity(secret.getId(), secret, Resource.SECRET);
        return scSecretService.save(secret, getCurrentUser());
    }

    @ApiOperation(value = "Update Secret Description",
            notes = "Updates the description of the existing Secret by secretId. " +
                    "Only the description can be updated. " +
                    "Referencing a non-existing Secret Id will cause a 'Not Found' error.")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN')")
    @PutMapping("/secret/{id}/description")
    public SecretInfo updateSecretDescription(
            @Parameter(description = "Unique identifier of the Secret to update", required = true)
            @PathVariable UUID id,
            @Parameter(description = "New description for the Secret", example = "Description")
            @RequestBody Optional<String> description) throws Exception {
        SecretId secretId = new SecretId(id);
        Secret secret = new Secret(checkSecretId(secretId, Operation.WRITE));
        secret.setDescription(description.orElse(null));
        return scSecretService.save(secret, getCurrentUser());
    }

    @ApiOperation(value = "Update Secret value",
            notes = "Updates the value of the existing Secret by secretId. " +
                    "Referencing a non-existing Secret Id will cause a 'Not Found' error.")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN')")
    @PutMapping("/secret/{id}/value")
    public SecretInfo updateSecretValue(
            @Parameter(description = "Unique identifier of the Secret to update", required = true)
            @PathVariable UUID id,
            @Parameter(description = "New value for the Secret", example = "Description", required = true)
            @RequestBody String value) throws Exception {
        SecretId secretId = new SecretId(id);
        Secret secret = new Secret(checkSecretId(secretId, Operation.WRITE));
        secret.setValue(value);
        return scSecretService.save(secret, getCurrentUser());
    }

    @ApiOperation(value = "Delete secret by ID (deleteSecret)",
            notes = "Deletes the secret. Referencing non-existing Secret Id will cause an error." + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN')")
    @DeleteMapping(value = "/secret/{id}")
    public ResponseEntity<ScSecretDeleteResult> deleteSecret(@PathVariable UUID id) throws SconnectException {
        SecretId secretId = new SecretId(id);
        SecretInfo secretInfo = checkSecretId(secretId, Operation.DELETE);
        ScSecretDeleteResult result = scSecretService.delete(secretInfo, getCurrentUser());
        return (result.isSuccess() ? ResponseEntity.ok() : ResponseEntity.badRequest()).body(result);
    }

    @ApiOperation(value = "Get Tenant Secret infos (getSecretInfos)",
            notes = "Returns a page of secret infos owned by tenant. " + PAGE_DATA_PARAMETERS + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN')")
    @GetMapping(value = "/secrets", params = {"pageSize", "page"})
    public PageData<SecretInfo> getSecretInfos(@Parameter(description = PAGE_SIZE_DESCRIPTION, required = true)
                                               @RequestParam int pageSize,
                                               @Parameter(description = PAGE_NUMBER_DESCRIPTION, required = true)
                                               @RequestParam int page,
                                               @Parameter(description = SECRET_TEXT_SEARCH_DESCRIPTION)
                                               @RequestParam(required = false) String textSearch,
                                               @Parameter(description = SORT_PROPERTY_DESCRIPTION, schema = @Schema(allowableValues = {"name"}))
                                               @RequestParam(required = false) String sortProperty,
                                               @Parameter(description = SORT_ORDER_DESCRIPTION, schema = @Schema(allowableValues = {"ASC", "DESC"}))
                                               @RequestParam(required = false) String sortOrder) throws SconnectException {
        accessControlService.checkPermission(getCurrentUser(), Resource.SECRET, Operation.READ);
        PageLink pageLink = createPageLink(pageSize, page, textSearch, sortProperty, sortOrder);
        return checkNotNull(secretService.findSecretInfosByTenantId(getTenantId(), pageLink));
    }

    @ApiOperation(value = "Get Tenant Secret names (getSecretNames)",
            notes = "Returns a page of secret names owned by tenant. " + PAGE_DATA_PARAMETERS + TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN')")
    @GetMapping(value = "/secret/names")
    public List<String> getSecretNames() throws SconnectException {
        accessControlService.checkPermission(getCurrentUser(), Resource.SECRET, Operation.READ);
        return checkNotNull(secretService.findSecretNamesByTenantId(getTenantId()));
    }

    @ApiOperation(value = "Get Secret info by Id (getSecretInfoById)", notes = TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN')")
    @GetMapping(value = "/secret/{id}/info")
    public SecretInfo getSecretInfoById(@PathVariable UUID id) throws SconnectException {
        SecretId secretId = new SecretId(id);
        return checkSecretId(secretId, Operation.READ);
    }

    @ApiOperation(value = "Get Secret info by name (getSecretInfoByName)", notes = TENANT_AUTHORITY_PARAGRAPH)
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN')")
    @GetMapping(value = "/secret")
    public SecretInfo getSecretInfoByName(@RequestParam String name) throws SconnectException {
        checkParameter("name", name);
        accessControlService.checkPermission(getCurrentUser(), Resource.SECRET, Operation.READ);
        return checkNotNull(secretService.findSecretInfoByName(getTenantId(), name));
    }

}
