// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.sync.versioncontrol.data;

import lombok.Data;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.EntityId;

import java.util.List;

@Data
public class EntityTypeExportTask {

    private final List<CustomerId> parents;
    private final EntityId ownerId;

}
