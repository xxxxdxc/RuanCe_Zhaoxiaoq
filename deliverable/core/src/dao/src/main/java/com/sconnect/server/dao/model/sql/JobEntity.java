// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.model.sql;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityIdFactory;
import com.sconnect.server.common.data.id.JobId;
import com.sconnect.server.common.data.job.Job;
import com.sconnect.server.common.data.job.JobConfiguration;
import com.sconnect.server.common.data.job.JobResult;
import com.sconnect.server.common.data.job.JobStatus;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.dao.model.BaseSqlEntity;
import com.sconnect.server.dao.model.ModelConstants;
import com.sconnect.server.dao.util.mapping.JsonConverter;

import java.util.UUID;

@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@Entity
@Table(name = ModelConstants.JOB_TABLE_NAME)
public class JobEntity extends BaseSqlEntity<Job> {

    @Column(name = ModelConstants.TENANT_ID_PROPERTY, nullable = false)
    private UUID tenantId;

    @Column(name = ModelConstants.CUSTOMER_ID_PROPERTY)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = ModelConstants.JOB_TYPE_PROPERTY, nullable = false)
    private JobType type;

    @Column(name = ModelConstants.JOB_KEY_PROPERTY, nullable = false)
    private String key;

    @Column(name = ModelConstants.JOB_ENTITY_ID_PROPERTY, nullable = false)
    private UUID entityId;

    @Enumerated(EnumType.STRING)
    @Column(name = ModelConstants.JOB_ENTITY_TYPE_PROPERTY, nullable = false)
    private EntityType entityType;

    @Enumerated(EnumType.STRING)
    @Column(name = ModelConstants.JOB_STATUS_PROPERTY, nullable = false)
    private JobStatus status;

    @Convert(converter = JsonConverter.class)
    @Column(name = ModelConstants.JOB_CONFIGURATION_PROPERTY, nullable = false)
    private JsonNode configuration;

    @Convert(converter = JsonConverter.class)
    @Column(name = ModelConstants.JOB_RESULT_PROPERTY)
    private JsonNode result;

    public JobEntity(Job job) {
        super(job);
        this.tenantId = getTenantUuid(job.getTenantId());
        if (job.getCustomerId() != null) {
            this.customerId = job.getCustomerId().getId();
        }
        this.type = job.getType();
        this.key = job.getKey();
        this.entityId = job.getEntityId().getId();
        this.entityType = job.getEntityId().getEntityType();
        this.status = job.getStatus();
        this.configuration = toJson(job.getConfiguration());
        this.result = toJson(job.getResult());
    }

    @Override
    public Job toData() {
        Job job = new Job();
        job.setId(new JobId(id));
        job.setCreatedTime(createdTime);
        job.setTenantId(getTenantId(tenantId));
        job.setCustomerId(customerId != null ? new CustomerId(customerId) : null);
        job.setType(type);
        job.setKey(key);
        job.setEntityId(EntityIdFactory.getByTypeAndUuid(entityType, entityId));
        job.setStatus(status);
        job.setConfiguration(fromJson(configuration, JobConfiguration.class));
        job.setResult(fromJson(result, JobResult.class));
        return job;
    }

}
