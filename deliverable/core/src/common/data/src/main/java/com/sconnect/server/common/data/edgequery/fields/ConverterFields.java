// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.edgequery.fields;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.sconnect.server.common.data.converter.ConverterType;

import java.util.UUID;

import static com.sconnect.server.common.data.edgequery.fields.FieldsUtil.getText;

@Data
@NoArgsConstructor
@SuperBuilder
public class ConverterFields extends AbstractEntityFields {

    private String type;
    private String additionalInfo;

    public ConverterFields(UUID id, long createdTime, UUID tenantId, String name, Long version, ConverterType type, JsonNode additionalInfo) {
        super(id, createdTime, tenantId, name, version);
        this.type = type.name();
        this.additionalInfo = getText(additionalInfo);
    }
}
