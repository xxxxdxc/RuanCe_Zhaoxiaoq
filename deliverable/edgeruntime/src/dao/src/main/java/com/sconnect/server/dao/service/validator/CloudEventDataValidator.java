// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.service.validator;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.service.DataValidator;
import com.sconnect.server.exception.DataValidationException;

@Component
public class CloudEventDataValidator extends DataValidator<CloudEvent> {

    @Override
    protected void validateDataImpl(TenantId tenantId, CloudEvent cloudEvent) {
        if (cloudEvent.getAction() == null) {
            throw new DataValidationException("Edge Event action should be specified!");
        }
    }
}
