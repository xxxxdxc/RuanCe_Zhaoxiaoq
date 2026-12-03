// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.attributes;

import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.kv.AttributeKvEntry;
import com.sconnect.server.dao.exception.IncorrectParameterException;
import com.sconnect.server.dao.service.Validator;
import com.sconnect.server.dao.util.KvUtils;

import java.util.List;

public class AttributeUtils {

    @Deprecated(since = "3.7.0")
    public static void validate(EntityId id, String scope) {
        Validator.validateId(id.getId(), uuid -> "Incorrect id " + uuid);
        Validator.validateString(scope, sc -> "Incorrect scope " + sc);
    }

    public static void validate(EntityId id, AttributeScope scope) {
        Validator.validateId(id.getId(), uuid -> "Incorrect id " + uuid);
        Validator.checkNotNull(scope, "Incorrect scope " + scope);
    }

    public static void validate(List<AttributeKvEntry> kvEntries,  boolean valueNoXssValidation) {
        kvEntries.forEach(tsKvEntry -> validate(tsKvEntry, valueNoXssValidation));
    }

    public static void validate(AttributeKvEntry kvEntry, boolean valueNoXssValidation) {
        KvUtils.validate(kvEntry, valueNoXssValidation);
        if (kvEntry.getDataType() == null) {
            throw new IncorrectParameterException("Incorrect kvEntry. Data type can't be null");
        } else {
            Validator.validateString(kvEntry.getKey(), "Incorrect kvEntry. Key can't be empty");
            Validator.validatePositiveNumber(kvEntry.getLastUpdateTs(), "Incorrect last update ts. Ts should be positive");
        }
    }
}
