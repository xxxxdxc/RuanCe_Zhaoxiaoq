// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.sync.solution;

import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.sync.solution.SolutionData;
import com.sconnect.server.common.data.sync.solution.SolutionExportRequest;
import com.sconnect.server.common.data.sync.solution.SolutionExportResponse;
import com.sconnect.server.common.data.sync.solution.SolutionImportResult;
import com.sconnect.server.common.data.sync.solution.SolutionValidationResult;
import com.sconnect.server.service.security.model.SecurityUser;

public interface SolutionExportImportService {

    SolutionExportResponse exportSolution(SecurityUser user, SolutionExportRequest request) throws SconnectException;

    SolutionImportResult importSolution(SecurityUser user, SolutionData solutionData) throws SconnectException;

    SolutionValidationResult validateSolution(SecurityUser user, SolutionData solutionData) throws SconnectException;

}
