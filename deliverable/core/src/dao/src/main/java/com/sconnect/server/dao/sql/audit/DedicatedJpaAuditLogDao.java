// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql.audit;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.sconnect.server.common.data.audit.AuditLog;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.config.DedicatedEventsDataSource;
import com.sconnect.server.dao.sqlts.insert.sql.DedicatedEventsSqlPartitioningRepository;
import com.sconnect.server.dao.util.SqlDao;

import java.util.Collection;
import java.util.UUID;

import static com.sconnect.server.dao.config.DedicatedEventsJpaDaoConfig.EVENTS_JDBC_TEMPLATE;
import static com.sconnect.server.dao.config.DedicatedEventsJpaDaoConfig.EVENTS_PERSISTENCE_UNIT;
import static com.sconnect.server.dao.config.DedicatedEventsJpaDaoConfig.EVENTS_TRANSACTION_MANAGER;

@DedicatedEventsDataSource
@Component
@SqlDao
public class DedicatedJpaAuditLogDao extends JpaAuditLogDao {

    @Autowired
    @Qualifier(EVENTS_JDBC_TEMPLATE)
    private JdbcTemplate jdbcTemplate;
    @PersistenceContext(unitName = EVENTS_PERSISTENCE_UNIT)
    private EntityManager entityManager;

    public DedicatedJpaAuditLogDao(AuditLogRepository auditLogRepository, DedicatedEventsSqlPartitioningRepository partitioningRepository) {
        super(auditLogRepository, partitioningRepository);
    }

    @Transactional(transactionManager = EVENTS_TRANSACTION_MANAGER)
    @Override
    public AuditLog save(TenantId tenantId, AuditLog domain) {
        return super.save(tenantId, domain);
    }

    @Transactional(transactionManager = EVENTS_TRANSACTION_MANAGER)
    @Override
    public AuditLog saveAndFlush(TenantId tenantId, AuditLog domain) {
        return super.saveAndFlush(tenantId, domain);
    }

    @Transactional(transactionManager = EVENTS_TRANSACTION_MANAGER)
    @Override
    public void removeById(TenantId tenantId, UUID id) {
        super.removeById(tenantId, id);
    }

    @Transactional(transactionManager = EVENTS_TRANSACTION_MANAGER)
    @Override
    public void removeAllByIds(Collection<UUID> ids) {
        super.removeAllByIds(ids);
    }

    @Override
    protected EntityManager getEntityManager() {
        return entityManager;
    }

    @Override
    protected JdbcTemplate getJdbcTemplate() {
        return jdbcTemplate;
    }

}
