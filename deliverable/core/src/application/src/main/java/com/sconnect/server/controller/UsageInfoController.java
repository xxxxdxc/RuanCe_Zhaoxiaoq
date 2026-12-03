// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.common.data.UsageInfo;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.dao.usage.UsageInfoService;
import com.sconnect.server.queue.util.ScCoreComponent;

import static com.sconnect.server.common.data.exception.SconnectErrorCode.PERMISSION_DENIED;

@RestController
@ScCoreComponent
@RequestMapping("/api")
@Slf4j
public class UsageInfoController extends BaseController {

    @Autowired
    private UsageInfoService usageInfoService;

    @PreAuthorize("hasAuthority('TENANT_ADMIN')")
    @GetMapping(value = "/usage")
    public UsageInfo getTenantUsageInfo() throws SconnectException {
        if (!getMergedUserPermissions(getCurrentUser(), false).hasGenericPermission(Resource.ALL, Operation.READ)) {
            throw new SconnectException("You don't have permission to read UsageInfo!", PERMISSION_DENIED);
        }
        return checkNotNull(usageInfoService.getUsageInfo(getCurrentUser().getTenantId()));
    }

}
