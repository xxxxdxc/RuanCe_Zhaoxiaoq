// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.job;

import lombok.Data;
import com.sconnect.server.common.data.id.JobId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.task.TaskResult;

import java.util.ArrayList;
import java.util.List;

@Data
public class JobStats {

    private final TenantId tenantId;
    private final JobId jobId;
    private final List<TaskResult> taskResults = new ArrayList<>();
    private Integer totalTasksCount;

}
