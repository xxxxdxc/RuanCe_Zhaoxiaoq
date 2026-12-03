// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.solutions.data.definition;

import com.sconnect.server.common.data.EntityType;

public interface EntityDefinition {

    String getName();

    EntityType getEntityType();

}
