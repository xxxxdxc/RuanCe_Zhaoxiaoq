// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.sql.resource;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.sconnect.server.common.data.ScResourceDataInfo;
import com.sconnect.server.dao.ExportableEntityRepository;
import com.sconnect.server.dao.model.sql.ScResourceEntity;

import java.util.List;
import java.util.UUID;

public interface ScResourceRepository extends JpaRepository<ScResourceEntity, UUID>, ExportableEntityRepository<ScResourceEntity> {

    ScResourceEntity findByTenantIdAndResourceTypeAndResourceKey(UUID tenantId, String resourceType, String resourceKey);

    Page<ScResourceEntity> findAllByTenantId(UUID tenantId, Pageable pageable);

    @Query("SELECT tr FROM ScResourceEntity tr " +
            "WHERE tr.resourceType = :resourceType " +
            "AND (:resourceSubType IS NULL OR tr.resourceSubType = :resourceSubType) " +
            "AND (:searchText IS NULL OR ilike(tr.title, CONCAT('%', :searchText, '%')) = true) " +
            "AND (tr.tenantId = :tenantId " +
            "OR (tr.tenantId = :systemAdminId " +
            "AND NOT EXISTS " +
            "(SELECT sr FROM ScResourceEntity sr " +
            "WHERE sr.tenantId = :tenantId " +
            "AND sr.resourceType = :resourceType " +
            "AND tr.resourceKey = sr.resourceKey)))")
    Page<ScResourceEntity> findResourcesPage(
            @Param("tenantId") UUID tenantId,
            @Param("systemAdminId") UUID sysAdminId,
            @Param("resourceType") String resourceType,
            @Param("resourceSubType") String resourceSubType,
            @Param("searchText") String searchText,
            Pageable pageable);

    @Query("SELECT tr FROM ScResourceEntity tr " +
            "WHERE tr.resourceType = :resourceType " +
            "AND (:resourceSubType IS NULL OR tr.resourceSubType = :resourceSubType) " +
            "AND (:searchText IS NULL OR ilike(tr.title, CONCAT('%', :searchText, '%')) = true) " +
            "AND (tr.tenantId = :tenantId " +
            "OR (tr.tenantId = :systemAdminId " +
            "AND NOT EXISTS " +
            "(SELECT sr FROM ScResourceEntity sr " +
            "WHERE sr.tenantId = :tenantId " +
            "AND sr.resourceType = :resourceType " +
            "AND tr.resourceKey = sr.resourceKey)))")
    List<ScResourceEntity> findResources(@Param("tenantId") UUID tenantId,
                                         @Param("systemAdminId") UUID sysAdminId,
                                         @Param("resourceType") String resourceType,
                                         @Param("resourceSubType") String resourceSubType,
                                         @Param("searchText") String searchText);

    @Query("SELECT tr FROM ScResourceEntity tr " +
            "WHERE tr.resourceType = :resourceType " +
            "AND tr.resourceKey in (:resourceIds) " +
            "AND (tr.tenantId = :tenantId " +
            "OR (tr.tenantId = :systemAdminId " +
            "AND NOT EXISTS " +
            "(SELECT sr FROM ScResourceEntity sr " +
            "WHERE sr.tenantId = :tenantId " +
            "AND sr.resourceType = :resourceType " +
            "AND tr.resourceKey = sr.resourceKey)))")
    List<ScResourceEntity> findResourcesByIds(@Param("tenantId") UUID tenantId,
                                              @Param("systemAdminId") UUID sysAdminId,
                                              @Param("resourceType") String resourceType,
                                              @Param("resourceIds") String[] objectIds);

    @Query(value = "SELECT COALESCE(SUM(LENGTH(r.data)), 0) FROM resource r WHERE r.tenant_id = :tenantId", nativeQuery = true)
    Long sumDataSizeByTenantId(@Param("tenantId") UUID tenantId);

    @Query("SELECT r.data FROM ScResourceEntity r WHERE r.id = :id")
    byte[] getDataById(@Param("id") UUID id);

    @Query(value = "SELECT COALESCE(preview, data) FROM resource WHERE id = :id", nativeQuery = true)
    byte[] getPreviewById(@Param("id") UUID id);

    @Query(value = "SELECT length(r.data) FROM resource r WHERE r.id = :id", nativeQuery = true)
    long getDataSizeById(@Param("id") UUID id);

    @Query("SELECT externalId FROM ScResourceInfoEntity WHERE id = :id")
    UUID getExternalIdByInternal(@Param("id") UUID internalId);

    @Query("SELECT r.id FROM ScResourceInfoEntity r WHERE r.tenantId = :tenantId")
    Page<UUID> findIdsByTenantId(@Param("tenantId") UUID tenantId, Pageable pageable);

    @Query("SELECT new com.sconnect.server.common.data.ScResourceDataInfo(r.data, r.descriptor) FROM ScResourceEntity r WHERE r.id = :id")
    ScResourceDataInfo getDataInfoById(UUID id);

    @Modifying
    @Query("DELETE FROM ScResourceEntity r WHERE r.resourceKey = :resourceKey AND r.tenantId != com.sconnect.server.common.data.id.EntityId.NULL_UUID")
    void deleteAllTenantResourceByResourceKey(String resourceKey);
}
