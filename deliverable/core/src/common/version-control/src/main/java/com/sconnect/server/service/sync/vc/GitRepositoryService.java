// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sync.versioncontrol;

import org.eclipse.jgit.api.errors.GitAPIException;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.sync.versioncontrol.BranchInfo;
import com.sconnect.server.common.data.sync.versioncontrol.EntityVersion;
import com.sconnect.server.common.data.sync.versioncontrol.RepositorySettings;
import com.sconnect.server.common.data.sync.versioncontrol.VersionCreationResult;
import com.sconnect.server.common.data.sync.versioncontrol.VersionedEntityInfo;
import com.sconnect.server.service.sync.versioncontrol.GitRepository.Diff;
import com.sconnect.server.service.sync.versioncontrol.GitRepository.RepoFile;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public interface GitRepositoryService {

    Set<TenantId> getActiveRepositoryTenants();

    void prepareCommit(PendingCommit pendingCommit);

    PageData<EntityVersion> listVersions(TenantId tenantId, String branch, String path, PageLink pageLink) throws Exception;

    Stream<VersionedEntityInfo> listEntitiesAtVersion(TenantId tenantId, String versionId, String folder, EntityType entityType, boolean groups, boolean recursive) throws Exception;

    void testRepository(TenantId tenantId, RepositorySettings settings) throws Exception;

    void initRepository(TenantId tenantId, RepositorySettings settings, boolean fetch) throws Exception;

    RepositorySettings getRepositorySettings(TenantId tenantId) throws Exception;

    void clearRepository(TenantId tenantId) throws IOException;

    void add(PendingCommit commit, String relativePath, String entityDataJson) throws IOException;

    void deleteFolderContent(PendingCommit commit, String folder, boolean recursively) throws IOException;

    VersionCreationResult push(PendingCommit commit);

    void cleanUp(PendingCommit commit);

    void abort(PendingCommit commit);

    List<BranchInfo> listBranches(TenantId tenantId);

    String getFileContentAtCommit(TenantId tenantId, String relativePath, String versionId);

    List<Diff> getVersionsDiffList(TenantId tenantId, String path, String versionId1, String versionId2) throws IOException;

    String getContentsDiff(TenantId tenantId, String content1, String content2) throws IOException;

    void fetch(TenantId tenantId) throws GitAPIException;

    List<RepoFile> listFiles(TenantId tenantId, String versionId, String path, int depth);

}
