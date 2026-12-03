// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.service.validator;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.domain.Domain;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.exception.IncorrectParameterException;

@Component
public class DomainDataValidator extends AbstractHasOtaPackageValidator<Domain> {

    @Override
    protected void validateDataImpl(TenantId tenantId, Domain domain) {
        if (!isValidDomain(domain.getName())) {
            throw new IncorrectParameterException("Domain name " + domain.getName() + " is invalid");
        }
    }
}
