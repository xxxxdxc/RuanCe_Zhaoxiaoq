// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.cf;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.cf.CalculatedFieldType;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CalculatedFieldId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.service.entitiy.cf.CalculatedFieldReprocessingValidator.CfReprocessingValidationResult;
import com.sconnect.server.service.security.model.SecurityUser;

public interface ScCalculatedFieldService {

    CalculatedField save(CalculatedField calculatedField, SecurityUser user) throws SconnectException;

    CalculatedField findById(CalculatedFieldId calculatedFieldId, SecurityUser user);

    PageData<CalculatedField> findByTenantIdAndEntityId(TenantId tenantId, EntityId entityId, CalculatedFieldType type, PageLink pageLink);

    void delete(CalculatedField calculatedField, User user);

    void delete(CalculatedFieldId calculatedFieldId, User user);

    CfReprocessingValidationResult validateForReprocessing(CalculatedField calculatedField);

    JsonNode executeTestScript(TenantId tenantId, JsonNode inputParams);

}
