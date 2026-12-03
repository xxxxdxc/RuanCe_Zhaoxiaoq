// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.solutions;

import jakarta.servlet.http.HttpServletRequest;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.iot_hub.SolutionTemplateInstalledItemDescriptor;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.solutions.data.solution.SolutionInstallResponse;

import java.util.List;

public interface SolutionService {

    SolutionInstallResponse installSolution(SecurityUser user, TenantId tenantId, byte[] zipData, HttpServletRequest request) throws Exception;

    void deleteSolution(TenantId tenantId, SolutionTemplateInstalledItemDescriptor descriptor, SecurityUser user) throws SconnectException;

}
