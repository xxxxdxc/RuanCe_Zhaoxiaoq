// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.sync.versioncontrol;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import com.sconnect.server.common.data.sync.ie.EntityExportData;

@Schema
@Data
@AllArgsConstructor
public class EntityDataDiff {
    @Schema(implementation = EntityExportData.class)
    private EntityExportData<?> currentVersion;
    @Schema(implementation = EntityExportData.class)
    private EntityExportData<?> otherVersion;
}
