// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.api;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.id.JobId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.Job;
import com.sconnect.server.common.msg.queue.ScCallback;

public interface JobManager {

    ListenableFuture<Job> submitJob(Job job);

    ListenableFuture<Job> submitJob(Job job, ScCallback finishCallback);

    void cancelJob(TenantId tenantId, JobId jobId);

    void reprocessJob(TenantId tenantId, JobId jobId);

    void onJobUpdate(Job job);

}
