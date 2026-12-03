// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.relation.RelationTypeGroup;

import java.util.UUID;

public record RelationData(UUID fromId, EntityType fromType, UUID toId, EntityType toType, String type,
                           RelationTypeGroup typeGroup) {

}
