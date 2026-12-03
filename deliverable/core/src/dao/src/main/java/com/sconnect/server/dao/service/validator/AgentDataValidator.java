// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.service.validator;

import lombok.AllArgsConstructor;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.StringUtils;
import com.sconnect.server.common.data.agent.Agent;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.agent.AgentDao;
import com.sconnect.server.dao.customer.CustomerDao;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.dao.tenant.TenantService;
import com.sconnect.server.exception.DataValidationException;

import static com.sconnect.server.dao.model.ModelConstants.NULL_UUID;

@Component
@AllArgsConstructor
public class AgentDataValidator extends DataValidator<Agent> {

    private final AgentDao agentDao;
    private final CustomerDao customerDao;
    private final TenantService tenantService;

    @Override
    protected void validateCreate(TenantId tenantId, Agent agent) {
        validateNumberOfEntitiesPerTenant(tenantId, EntityType.AGENT);
    }

    @Override
    protected Agent validateUpdate(TenantId tenantId, Agent agent) {
        Agent old = agentDao.findById(agent.getTenantId(), agent.getId().getId());
        if (old == null) {
            throw new DataValidationException("Can't update non existing agent!");
        }
        return old;
    }

    @Override
    protected void validateDataImpl(TenantId tenantId, Agent agent) {
        validateString("Agent name", agent.getName());
        if (StringUtils.isEmpty(agent.getRoutingKey())) {
            throw new DataValidationException("Agent routing key should be specified!");
        }
        if (StringUtils.isEmpty(agent.getSecret())) {
            throw new DataValidationException("Agent secret should be specified!");
        }
        if (agent.getTenantId() == null) {
            throw new DataValidationException("Agent should be assigned to tenant!");
        } else {
            if (!tenantService.tenantExists(agent.getTenantId())) {
                throw new DataValidationException("Agent is referencing to non-existent tenant!");
            }
        }
        if (agent.getCustomerId() == null) {
            agent.setCustomerId(new CustomerId(NULL_UUID));
        } else if (!agent.getCustomerId().getId().equals(NULL_UUID)) {
            Customer customer = customerDao.findById(tenantId, agent.getCustomerId().getId());
            if (customer == null) {
                throw new DataValidationException("Can't assign agent to non-existent customer!");
            }
            if (!customer.getTenantId().equals(agent.getTenantId())) {
                throw new DataValidationException("Can't assign agent to customer from different tenant!");
            }
        }
    }
}
