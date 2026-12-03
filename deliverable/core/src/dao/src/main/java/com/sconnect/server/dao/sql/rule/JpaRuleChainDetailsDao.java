// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql.rule;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.rule.RuleChainDetails;
import com.sconnect.server.dao.DaoUtil;
import com.sconnect.server.dao.model.sql.RuleChainDetailsEntity;
import com.sconnect.server.dao.rule.RuleChainDetailsDao;
import com.sconnect.server.dao.sql.JpaAbstractDao;
import com.sconnect.server.dao.util.SqlDao;
import com.sconnect.server.exception.DataValidationException;

import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
@SqlDao
@RequiredArgsConstructor
public class JpaRuleChainDetailsDao extends JpaAbstractDao<RuleChainDetailsEntity, RuleChainDetails> implements RuleChainDetailsDao {

    private final RuleChainDetailsRepository ruleChainDetailsRepository;

    @Override
    public RuleChainDetails findById(TenantId tenantId, UUID key) {
        Optional<RuleChainDetailsEntity> entity = getRepository().findById(key);
        // Detaching to avoid stale version conflict with RuleChainEntity which maps to the same table.
        // Without detach, a loaded RuleChainDetailsEntity stays in the persistence context and becomes stale
        // when the same row is updated via RuleChainEntity (e.g. during rule chain import with circular references).
        entity.ifPresent(e -> getEntityManager().detach(e));
        return DaoUtil.getData(entity);
    }

    @Override
    protected RuleChainDetailsEntity doSave(RuleChainDetailsEntity entity, boolean isNew, boolean flush) {
        try {
            return super.doSave(entity, isNew, flush);
        } catch (Exception e) {
            String rootMsg = ExceptionUtils.getRootCauseMessage(e);
            if (StringUtils.contains(rootMsg, "value too long")) {
                throw new DataValidationException("Rule chain notes data is too large. Please reduce the number or size of notes.");
            }
            throw e;
        }
    }

    @Override
    protected Class<RuleChainDetailsEntity> getEntityClass() {
        return RuleChainDetailsEntity.class;
    }

    @Override
    protected JpaRepository<RuleChainDetailsEntity, UUID> getRepository() {
        return ruleChainDetailsRepository;
    }

}
