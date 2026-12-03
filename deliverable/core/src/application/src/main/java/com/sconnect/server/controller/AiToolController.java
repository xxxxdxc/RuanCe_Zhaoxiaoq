// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.ai.tool.AiToolService;
import com.sconnect.server.service.security.model.SecurityUser;

@RequiredArgsConstructor
@RestController
@ScCoreComponent
@RequestMapping("/api/ai/tools")
class AiToolController extends BaseController {

    private final AiToolService aiToolService;

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @PostMapping("/resolve-approval")
    public JsonNode resolveToolApproval(@RequestBody JsonNode decision) throws SconnectException {
        SecurityUser user = getCurrentUser();
        accessControlService.checkPermission(user, Resource.AI, Operation.WRITE);
        return aiToolService.resolveToolApproval(decision, user);
    }

}
