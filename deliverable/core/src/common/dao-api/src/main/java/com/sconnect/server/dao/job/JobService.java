// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.job;

import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.JobId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.job.Job;
import com.sconnect.server.common.data.job.JobFilter;
import com.sconnect.server.common.data.job.JobStats;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.entity.EntityDaoService;

public interface JobService extends EntityDaoService {

    Job saveJob(TenantId tenantId, Job job);

    Job findJobById(TenantId tenantId, JobId jobId);

    void cancelJob(TenantId tenantId, JobId jobId);

    void markAsFailed(TenantId tenantId, JobId jobId, String error);

    void processStats(TenantId tenantId, JobId jobId, JobStats jobStats);

    PageData<Job> findJobsByFilter(TenantId tenantId, JobFilter filter, PageLink pageLink);

    Job findLatestJobByKey(TenantId tenantId, String key);

    void deleteJob(TenantId tenantId, JobId jobId);

    int deleteJobsByEntityId(TenantId tenantId, EntityId entityId);

}
