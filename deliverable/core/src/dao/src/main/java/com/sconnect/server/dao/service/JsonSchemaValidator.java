// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.service;

import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import com.sconnect.common.util.JsonSchemaUtils;
import com.sconnect.server.common.data.validation.ValidJsonSchema;

public final class JsonSchemaValidator implements ConstraintValidator<ValidJsonSchema, ObjectNode> {

    @Override
    public boolean isValid(ObjectNode schema, ConstraintValidatorContext context) {
        return schema == null || JsonSchemaUtils.isValidJsonSchema(schema);
    }

}
