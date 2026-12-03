// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql.cloud;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.stats.StatsFactory;
import com.sconnect.server.dao.model.ModelConstants;
import com.sconnect.server.dao.model.sql.TsKvCloudEventEntity;
import com.sconnect.server.dao.sql.ScheduledLogExecutorComponent;
import com.sconnect.server.dao.sqlts.insert.sql.SqlPartitioningRepository;

import java.util.List;
import java.util.UUID;

@Slf4j
@Primary
@Component
public class JpaBaseTsKvCloudEventDao extends AbstractJpaCloudEventDao<TsKvCloudEventEntity> {

    private final TsKvCloudEventRepository tsKvCloudEventRepository;
    private final BaseCloudEventInsertRepository<TsKvCloudEventEntity> tsKvCloudEventInsertRepository;

    public JpaBaseTsKvCloudEventDao(ScheduledLogExecutorComponent logExecutor,
                                    StatsFactory statsFactory,
                                    SqlPartitioningRepository partitioningRepository,
                                    TsKvCloudEventRepository tsKvCloudEventRepository,
                                    BaseCloudEventInsertRepository<TsKvCloudEventEntity> tsKvCloudEventInsertRepository) {
        super(logExecutor, statsFactory, partitioningRepository);
        this.tsKvCloudEventRepository = tsKvCloudEventRepository;
        this.tsKvCloudEventInsertRepository = tsKvCloudEventInsertRepository;
    }

    @Override
    protected BaseCloudEventRepository<TsKvCloudEventEntity, UUID> getRepository() {
        return tsKvCloudEventRepository;
    }

    @Override
    protected String getTableName() {
        return ModelConstants.TS_KV_CLOUD_EVENT_COLUMN_FAMILY_NAME;
    }

    @Override
    protected String getLogName() {
        return "TsKv Cloud Event";
    }

    @Override
    protected String getStatsNamePrefix() {
        return "tskv.cloud.events";
    }

    @Override
    protected void saveEntities(List<TsKvCloudEventEntity> entities) {
        tsKvCloudEventInsertRepository.save(entities, getTableName());
    }

    @Override
    protected Class<TsKvCloudEventEntity> getEntityClass() {
        return TsKvCloudEventEntity.class;
    }

    @Override
    protected TsKvCloudEventEntity createEntity(CloudEvent cloudEvent) {
        return new TsKvCloudEventEntity(cloudEvent);
    }

}
