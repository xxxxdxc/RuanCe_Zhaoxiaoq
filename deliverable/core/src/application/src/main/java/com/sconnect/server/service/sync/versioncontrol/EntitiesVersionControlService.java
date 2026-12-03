// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sync.versioncontrol;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.sync.versioncontrol.BranchInfo;
import com.sconnect.server.common.data.sync.versioncontrol.EntityDataDiff;
import com.sconnect.server.common.data.sync.versioncontrol.EntityDataInfo;
import com.sconnect.server.common.data.sync.versioncontrol.EntityVersion;
import com.sconnect.server.common.data.sync.versioncontrol.RepositorySettings;
import com.sconnect.server.common.data.sync.versioncontrol.VersionCreationResult;
import com.sconnect.server.common.data.sync.versioncontrol.VersionLoadResult;
import com.sconnect.server.common.data.sync.versioncontrol.VersionedEntityInfo;
import com.sconnect.server.common.data.sync.versioncontrol.request.create.VersionCreateRequest;
import com.sconnect.server.common.data.sync.versioncontrol.request.load.VersionLoadRequest;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.List;
import java.util.UUID;

public interface EntitiesVersionControlService {

    ListenableFuture<UUID> saveEntitiesVersion(SecurityUser user, VersionCreateRequest request) throws Exception;

    VersionCreationResult getVersionCreateStatus(SecurityUser user, UUID requestId) throws SconnectException;

    ListenableFuture<PageData<EntityVersion>> listEntityVersions(TenantId tenantId, String branch, EntityId externalId, EntityId internalId, PageLink pageLink) throws Exception;

    ListenableFuture<PageData<EntityVersion>> listEntityTypeVersions(TenantId tenantId, String branch, EntityType entityType, PageLink pageLink) throws Exception;

    ListenableFuture<PageData<EntityVersion>> listVersions(TenantId tenantId, String branch, PageLink pageLink) throws Exception;

    ListenableFuture<List<VersionedEntityInfo>> listEntitiesAtVersion(TenantId tenantId, String versionId, EntityType entityType) throws Exception;

    ListenableFuture<List<VersionedEntityInfo>> listAllEntitiesAtVersion(TenantId tenantId, String versionId) throws Exception;

    UUID loadEntitiesVersion(SecurityUser user, VersionLoadRequest request) throws Exception;

    VersionLoadResult getVersionLoadStatus(SecurityUser user, UUID requestId) throws SconnectException;

    ListenableFuture<EntityDataDiff> compareEntityDataToVersion(SecurityUser user, EntityId entityId, String versionId) throws Exception;

    ListenableFuture<List<BranchInfo>> listBranches(TenantId tenantId) throws Exception;

    RepositorySettings getVersionControlSettings(TenantId tenantId);

    ListenableFuture<RepositorySettings> saveVersionControlSettings(TenantId tenantId, RepositorySettings versionControlSettings);

    ListenableFuture<Void> deleteVersionControlSettings(TenantId tenantId);

    ListenableFuture<Void> checkVersionControlAccess(TenantId tenantId, RepositorySettings settings) throws Exception;

    ListenableFuture<UUID> autoCommit(User user, EntityId entityId);

    ListenableFuture<UUID> autoCommit(User user, EntityType entityType, List<UUID> entityIds);

    ListenableFuture<UUID> autoCommit(User user, EntityType entityType, EntityGroupId groupId) throws Exception;

    ListenableFuture<EntityDataInfo> getEntityDataInfo(User user, EntityId externalId, EntityId internalId, String versionId);

}
