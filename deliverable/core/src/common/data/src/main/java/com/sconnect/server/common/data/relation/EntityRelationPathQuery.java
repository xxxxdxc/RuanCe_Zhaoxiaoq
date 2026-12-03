// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.relation;

import com.sconnect.server.common.data.id.EntityId;

import java.util.List;

public record EntityRelationPathQuery(EntityId rootEntityId, List<RelationPathLevel> levels) {

}
