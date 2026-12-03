// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.sync.versioncontrol;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class EntityVersionsDiff {
    private EntityId externalId;
    private EntityExportData<?> entityDataAtVersion1;
    private EntityExportData<?> entityDataAtVersion2;
    private String rawDiff;
}
