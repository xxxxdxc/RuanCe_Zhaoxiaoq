// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edgequery;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryState.EdgeQuerySyncStatus;

import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class EdgeQuerySyncState {
    private EdgeQuerySyncStatus status;
    private Set<ObjectType> objectTypes;
}
