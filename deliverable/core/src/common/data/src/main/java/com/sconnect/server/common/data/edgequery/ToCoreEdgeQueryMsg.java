// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.edgequery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.edgequery.EdgeQueryState.EdgeQuerySyncStatus;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ToCoreEdgeQueryMsg {

    private EdgeQuerySyncRequest syncRequest;
    private Boolean apiEnabled;

    private EdgeQuerySyncStatus syncStatus;
    private Boolean edgeQueryReady;

}
