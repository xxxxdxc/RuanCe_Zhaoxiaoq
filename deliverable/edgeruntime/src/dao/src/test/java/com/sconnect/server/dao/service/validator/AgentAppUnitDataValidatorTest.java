// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.service.validator;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.sconnect.server.common.data.agent.AgentAppUnit;
import com.sconnect.server.common.data.agent.AgentAppUnitType;
import com.sconnect.server.common.data.agent.AgentApplication;
import com.sconnect.server.common.data.id.AgentApplicationId;
import com.sconnect.server.common.data.id.AgentAppUnitId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.agent.AgentApplicationService;
import com.sconnect.server.dao.agent.AgentAppUnitDao;
import com.sconnect.server.exception.DataValidationException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.willReturn;

@SpringBootTest(classes = AgentAppUnitDataValidator.class)
class AgentAppUnitDataValidatorTest {

    @MockitoBean
    AgentApplicationService agentApplicationService;
    @MockitoBean
    AgentAppUnitDao agentAppUnitDao;
    @Autowired
    AgentAppUnitDataValidator validator;

    TenantId tenantId = TenantId.fromUUID(UUID.fromString("9ef79cdf-37a8-4119-b682-2e7ed4e018da"));
    AgentApplicationId applicationId = new AgentApplicationId(UUID.fromString("7ef79cdf-37a8-4119-b682-2e7ed4e018da"));
    AgentAppUnitId unitId = new AgentAppUnitId(UUID.fromString("6ef79cdf-37a8-4119-b682-2e7ed4e018da"));

    @BeforeEach
    void setUp() {
        AgentApplication application = new AgentApplication(applicationId);
        application.setName("Test Application");
        willReturn(application).given(agentApplicationService).findById(eq(tenantId), eq(applicationId));
    }

    @Test
    void testValidateDataImpl_nullAgentApplicationId_thenException() {
        AgentAppUnit unit = new AgentAppUnit();
        unit.setIdentifier("id");
        unit.setType(AgentAppUnitType.CONTAINER);

        DataValidationException exception = Assertions.assertThrows(DataValidationException.class,
                () -> validator.validateDataImpl(tenantId, unit));
        assertThat(exception.getMessage()).containsIgnoringCase("assigned to agent application");
    }

    @Test
    void testValidateDataImpl_nonExistentAgentApplication_thenException() {
        AgentApplicationId nonExistentId = new AgentApplicationId(UUID.randomUUID());
        willReturn(null).given(agentApplicationService).findById(eq(tenantId), eq(nonExistentId));

        AgentAppUnit unit = new AgentAppUnit();
        unit.setAgentApplicationId(nonExistentId);
        unit.setIdentifier("id");
        unit.setType(AgentAppUnitType.CONTAINER);

        DataValidationException exception = Assertions.assertThrows(DataValidationException.class,
                () -> validator.validateDataImpl(tenantId, unit));
        assertThat(exception.getMessage()).contains("non-existent agent application");
    }

    @Test
    void testValidateDataImpl_blankIdentifier_thenException() {
        AgentAppUnit unit = new AgentAppUnit();
        unit.setAgentApplicationId(applicationId);
        unit.setIdentifier("  ");
        unit.setType(AgentAppUnitType.CONTAINER);

        DataValidationException exception = Assertions.assertThrows(DataValidationException.class,
                () -> validator.validateDataImpl(tenantId, unit));
        assertThat(exception.getMessage()).contains("identifier");
    }

    @Test
    void testValidateDataImpl_nullType_thenException() {
        AgentAppUnit unit = new AgentAppUnit();
        unit.setAgentApplicationId(applicationId);
        unit.setIdentifier("id");
        unit.setType(null);

        DataValidationException exception = Assertions.assertThrows(DataValidationException.class,
                () -> validator.validateDataImpl(tenantId, unit));
        assertThat(exception.getMessage()).contains("type");
    }

    @Test
    void testValidateDataImpl_valid_thenOK() {
        AgentAppUnit unit = new AgentAppUnit();
        unit.setAgentApplicationId(applicationId);
        unit.setIdentifier("unit-1");
        unit.setType(AgentAppUnitType.CONTAINER);

        Assertions.assertDoesNotThrow(() -> validator.validateDataImpl(tenantId, unit));
    }

    @Test
    void testValidateUpdate_nonExistentUnit_thenException() {
        AgentAppUnit unit = new AgentAppUnit(unitId);
        unit.setAgentApplicationId(applicationId);
        unit.setIdentifier("id");
        unit.setType(AgentAppUnitType.CONTAINER);
        willReturn(null).given(agentAppUnitDao).findById(eq(tenantId), eq(unitId.getId()));

        DataValidationException exception = Assertions.assertThrows(DataValidationException.class,
                () -> validator.validateUpdate(tenantId, unit));
        assertThat(exception.getMessage()).contains("non existing agent app unit");
    }

    @Test
    void testValidateUpdate_existingUnit_thenReturnsOld() {
        AgentAppUnit unit = new AgentAppUnit(unitId);
        unit.setAgentApplicationId(applicationId);
        unit.setIdentifier("new-id");
        unit.setType(AgentAppUnitType.VOLUME);
        AgentAppUnit oldUnit = new AgentAppUnit(unitId);
        oldUnit.setIdentifier("old-id");
        oldUnit.setType(AgentAppUnitType.CONTAINER);
        willReturn(oldUnit).given(agentAppUnitDao).findById(eq(tenantId), eq(unitId.getId()));

        AgentAppUnit result = validator.validateUpdate(tenantId, unit);
        assertThat(result).isSameAs(oldUnit);
    }
}
