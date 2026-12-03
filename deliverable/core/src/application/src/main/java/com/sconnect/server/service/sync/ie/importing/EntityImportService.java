// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sync.ie.importing;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ExportableEntity;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.common.data.sync.ie.EntityImportResult;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesImportCtx;

public interface EntityImportService<I extends EntityId, E extends ExportableEntity<I>, D extends EntityExportData<E>> {

    EntityImportResult<E> importEntity(EntitiesImportCtx ctx, D exportData) throws Exception;

    EntityType getEntityType();

}
