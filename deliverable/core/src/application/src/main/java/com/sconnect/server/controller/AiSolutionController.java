// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.thingsboard.ai.common.data.solution.SolutionStep;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ai.solution.AiSolutionService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.system.SystemSecurityService;

import java.util.List;
import java.util.UUID;

import static com.sconnect.server.config.SconnectSecurityConfiguration.AUTHORIZATION_HEADER;

@RequiredArgsConstructor
@RestController
@ScCoreComponent
@RequestMapping("/api/ai/solution")
public class AiSolutionController extends BaseController {

    private final AiSolutionService aiSolutionService;
    private final SystemSecurityService systemSecurityService;

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/start")
    public JsonNode startNew() throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        return aiSolutionService.startNew(user);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/{solutionId}")
    public JsonNode getSolution(@PathVariable UUID solutionId) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.READ);
        return aiSolutionService.getSolution(solutionId, user);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping("/infos")
    public JsonNode getSolutions() throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.READ);
        return aiSolutionService.getSolutions(user);
    }

    @Deprecated(forRemoval = true)
    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/{solutionId}/{step}/chat")
    public JsonNode chat(@PathVariable UUID solutionId,
                         @PathVariable SolutionStep step,
                         @RequestBody String message) throws SconnectException {
        return sendMessage(solutionId, step, new SolutionChatMessage(message, null));
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping(value = "/{solutionId}/{step}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    public JsonNode sendMessage(@PathVariable UUID solutionId,
                                @PathVariable SolutionStep step,
                                @RequestBody SolutionChatMessage request) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        return aiSolutionService.chat(solutionId, step, request.message(), request.resources(), user);
    }

    record SolutionChatMessage(String message, List<UUID> resources) {}

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/{solutionId}/create")
    public JsonNode createSolution(@PathVariable UUID solutionId) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        return aiSolutionService.createSolution(solutionId, user);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PutMapping("/{solutionId}/{dataKey}")
    public JsonNode updateData(@PathVariable UUID solutionId,
                               @PathVariable String dataKey,
                               @RequestBody JsonNode value) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        return aiSolutionService.updateData(solutionId, dataKey, value, user);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @DeleteMapping("/{solutionId}/{step}/clear")
    public void clearStep(@PathVariable UUID solutionId, @PathVariable SolutionStep step) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        aiSolutionService.clearStep(solutionId, step, user);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/{solutionId}/install")
    public JsonNode installSolution(@PathVariable UUID solutionId,
                                    @RequestHeader(AUTHORIZATION_HEADER) String scAccessToken,
                                    HttpServletRequest httpRequest) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        return aiSolutionService.installSolution(solutionId, scAccessToken, systemSecurityService.getBaseUrl(user.getTenantId(), user.getCustomerId(), httpRequest), user);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @DeleteMapping("/{solutionId}/uninstall")
    public JsonNode uninstallSolution(@PathVariable UUID solutionId,
                                      @RequestHeader(AUTHORIZATION_HEADER) String scAccessToken,
                                      HttpServletRequest httpRequest) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        return aiSolutionService.uninstallSolution(solutionId, scAccessToken, systemSecurityService.getBaseUrl(user.getTenantId(), user.getCustomerId(), httpRequest), user);
    }

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @DeleteMapping("/{solutionId}")
    public void deleteSolution(@PathVariable UUID solutionId) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        aiSolutionService.deleteSolution(solutionId, user);
    }

}
