// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.service.validator;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.tenant.TenantDao;

import java.util.UUID;

import static org.mockito.Mockito.verify;

@SpringBootTest(classes = TenantDataValidator.class)
class TenantDataValidatorTest {

    @MockitoBean
    TenantDao tenantDao;
    @MockitoSpyBean
    TenantDataValidator validator;
    TenantId tenantId = TenantId.fromUUID(UUID.fromString("9ef79cdf-37a8-4119-b682-2e7ed4e018da"));

    @Test
    void testValidateNameInvocation() {
        Tenant tenant = new Tenant();
        tenant.setTitle("Monster corporation ©");
        tenant.setEmail("support@sconnect.io");

        validator.validateDataImpl(tenantId, tenant);
        verify(validator).validateString("Tenant title", tenant.getTitle());
    }

}
