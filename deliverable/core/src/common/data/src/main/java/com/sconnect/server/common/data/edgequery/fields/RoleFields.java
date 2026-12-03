// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.edgequery.fields;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.sconnect.server.common.data.role.RoleType;

import java.util.UUID;

import static com.sconnect.server.common.data.edgequery.fields.FieldsUtil.getText;

@Data
@NoArgsConstructor
@SuperBuilder
public class RoleFields extends AbstractEntityFields {

    private String type;
    private String additionalInfo;

    public RoleFields(UUID id, long createdTime, UUID tenantId, UUID customerId, String name, Long version, RoleType type, JsonNode additionalInfo) {
        super(id, createdTime, tenantId, customerId, name, version);
        this.type = type.name();
        this.additionalInfo = getText(additionalInfo);
    }
}
