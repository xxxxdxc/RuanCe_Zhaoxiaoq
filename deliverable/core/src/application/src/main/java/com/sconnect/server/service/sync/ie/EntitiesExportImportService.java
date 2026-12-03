// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sync.ie;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ExportableEntity;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.sync.ie.EntityExportData;
import com.sconnect.server.common.data.sync.ie.EntityImportResult;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesExportCtx;
import com.sconnect.server.service.sync.versioncontrol.data.EntitiesImportCtx;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

public interface EntitiesExportImportService {

    <E extends ExportableEntity<I>, I extends EntityId> EntityExportData<E> exportEntity(EntitiesExportCtx<?> ctx, I entityId) throws SconnectException;

    <E extends ExportableEntity<I>, I extends EntityId> EntityExportData<E> exportEntity(EntitiesExportCtx<?> ctx, E entity) throws SconnectException;

    <E extends ExportableEntity<I>, I extends EntityId> EntityImportResult<E> importEntity(EntitiesImportCtx ctx, EntityExportData<E> exportData) throws Exception;

    /**
     * Imports a batch of entities in dependency order with two-pass resolution.
     * Sorts entity types by {@link #getEntityTypeComparatorForImport()}, imports each entity,
     * then reimports any entities with unresolved forward/circular references,
     * and finally saves all deferred references and relations.
     */
    void importEntities(EntitiesImportCtx ctx, Map<EntityType, List<EntityExportData<?>>> entities) throws SconnectException;

    void saveReferencesAndRelations(EntitiesImportCtx ctx) throws SconnectException;

    Comparator<EntityType> getEntityTypeComparatorForImport();

}
