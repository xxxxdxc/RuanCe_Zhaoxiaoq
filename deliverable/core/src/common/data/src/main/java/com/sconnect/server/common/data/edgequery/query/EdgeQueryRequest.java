// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.data.edgequery.query;

import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.permission.MergedUserPermissions;
import com.sconnect.server.common.data.query.EntityCountQuery;
import com.sconnect.server.common.data.query.EntityDataQuery;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EdgeQueryRequest {

    private EntityDataQuery entityDataQuery;
    private EntityCountQuery entityCountQuery;
    @JsonIncludeProperties({"genericPermissions", "groupPermissions"})
    private MergedUserPermissions userPermissions;

}
