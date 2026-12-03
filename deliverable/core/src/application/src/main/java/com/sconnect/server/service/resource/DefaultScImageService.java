// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.resource;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.sconnect.server.cluster.ScClusterService;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ImageDescriptor;
import com.sconnect.server.common.data.ResourceExportData;
import com.sconnect.server.common.data.ScImageDeleteResult;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.dao.resource.ImageCacheKey;
import com.sconnect.server.dao.resource.ImageService;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.entitiy.AbstractScEntityService;
import com.sconnect.server.service.security.model.SecurityUser;
import com.sconnect.server.service.security.permission.AccessControlService;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.sconnect.server.common.data.StringUtils.isNotEmpty;

@Service
@Slf4j
@ScCoreComponent
public class DefaultScImageService extends AbstractScEntityService implements ScImageService {

    private final ScClusterService clusterService;
    private final ImageService imageService;
    private final AccessControlService accessControlService;
    private final Cache<ImageCacheKey, String> etagCache;

    public DefaultScImageService(ScClusterService clusterService, ImageService imageService,
                                 AccessControlService accessControlService,
                                 @Value("${cache.image.etag.timeToLiveInMinutes:44640}") int cacheTtl,
                                 @Value("${cache.image.etag.maxSize:10000}") int cacheMaxSize) {
        this.clusterService = clusterService;
        this.imageService = imageService;
        this.accessControlService = accessControlService;
        this.etagCache = Caffeine.newBuilder()
                .expireAfterAccess(cacheTtl, TimeUnit.MINUTES)
                .maximumSize(cacheMaxSize)
                .build();
    }

    @Override
    public String getETag(ImageCacheKey imageCacheKey) {
        return etagCache.getIfPresent(imageCacheKey);
    }

    @Override
    public void putETag(ImageCacheKey imageCacheKey, String etag) {
        etagCache.put(imageCacheKey, etag);
    }

    @Override
    public void evictETags(ImageCacheKey imageCacheKey) {
        etagCache.invalidate(imageCacheKey);
        if (imageCacheKey.getPublicResourceKey() == null) {
            etagCache.invalidate(imageCacheKey.withPreview(true));
        }
    }

    @Override
    public ScResourceInfo save(ScResource image, User user) throws Exception {
        ActionType actionType = image.getId() == null ? ActionType.ADDED : ActionType.UPDATED;
        TenantId tenantId = image.getTenantId();
        try {
            var oldEtag = getEtag(image);
            ScResourceInfo existingImage = null;
            if (image.getId() == null && isNotEmpty(image.getResourceKey())) {
                if (user.isCustomerUser()) {
                    existingImage = imageService.getImageInfoByTenantIdAndCustomerIdAndKey(tenantId, user.getCustomerId(), image.getResourceKey());
                } else {
                    existingImage = imageService.getImageInfoByTenantIdAndKey(tenantId, image.getResourceKey());
                }
                if (existingImage != null) {
                    image.setId(existingImage.getId());
                }
            }
            ScResourceInfo savedImage = imageService.saveImage(image);
            logEntityActionService.logEntityAction(tenantId, savedImage.getId(), savedImage, actionType, user);

            List<ImageCacheKey> toEvict = new ArrayList<>();
            if (oldEtag.isPresent()) {
                var newEtag = getEtag(savedImage);
                if (newEtag.isPresent() && !oldEtag.get().equals(newEtag.get())) {
                    toEvict.add(ImageCacheKey.forImage(tenantId, image.getResourceKey()));
                    if (image.isPublic()) {
                        toEvict.add(ImageCacheKey.forPublicImage(savedImage.getPublicResourceKey()));
                    }
                }
            }
            if (existingImage != null && image.isPublic() != existingImage.isPublic()) {
                toEvict.add(ImageCacheKey.forPublicImage(image.getPublicResourceKey()));
            }
            if (!toEvict.isEmpty()) {
                evictFromCache(tenantId, toEvict);
            }
            return savedImage;
        } catch (Exception e) {
            image.setData(null);
            logEntityActionService.logEntityAction(tenantId, emptyId(EntityType.SC_RESOURCE), new ScResourceInfo(image), actionType, user, e);
            throw e;
        }
    }

    private Optional<String> getEtag(ScResourceInfo image) throws JsonProcessingException {
        var descriptor = image.getDescriptor(ImageDescriptor.class);
        return Optional.ofNullable(descriptor != null ? descriptor.getEtag() : null);
    }

    private Optional<String> getPreviewEtag(ScResourceInfo image) throws JsonProcessingException {
        var descriptor = image.getDescriptor(ImageDescriptor.class);
        descriptor = descriptor != null ? descriptor.getPreviewDescriptor() : null;
        return Optional.ofNullable(descriptor != null ? descriptor.getEtag() : null);
    }

    @Override
    public ScResourceInfo save(ScResourceInfo imageInfo, ScResourceInfo oldImageInfo, User user) {
        TenantId tenantId = imageInfo.getTenantId();
        ScResourceId imageId = imageInfo.getId();
        try {
            imageInfo = imageService.saveImageInfo(imageInfo);
            logEntityActionService.logEntityAction(tenantId, imageId, imageInfo, ActionType.UPDATED, user);

            if (imageInfo.isPublic() != oldImageInfo.isPublic()) {
                evictFromCache(tenantId, List.of(ImageCacheKey.forPublicImage(imageInfo.getPublicResourceKey())));
            }
            return imageInfo;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, imageId, imageInfo, ActionType.UPDATED, user, e);
            throw e;
        }
    }

    @Override
    public ScImageDeleteResult delete(ScResourceInfo imageInfo, User user, boolean force) {
        TenantId tenantId = imageInfo.getTenantId();
        ScResourceId imageId = imageInfo.getId();
        try {
            ScImageDeleteResult result = imageService.deleteImage(imageInfo, force);
            if (result.isSuccess()) {
                logEntityActionService.logEntityAction(tenantId, imageId, imageInfo, ActionType.DELETED, user, imageId.toString());

                List<ImageCacheKey> toEvict = new ArrayList<>();
                toEvict.add(ImageCacheKey.forImage(tenantId, imageInfo.getResourceKey()));
                if (imageInfo.isPublic()) {
                    toEvict.add(ImageCacheKey.forPublicImage(imageInfo.getPublicResourceKey()));
                }
                evictFromCache(tenantId, toEvict);
            }
            return result;
        } catch (Exception e) {
            logEntityActionService.logEntityAction(tenantId, imageId, ActionType.DELETED, user, e, imageId.toString());
            throw e;
        }
    }

    @Override
    public ScResourceInfo importImage(ResourceExportData imageData, boolean checkExisting, SecurityUser user) throws Exception {
        ScResource image = imageService.toImage(user.getTenantId(), user.getCustomerId(), imageData, checkExisting);
        if (checkExisting && image.getId() != null) {
            accessControlService.checkPermission(user, Resource.SC_RESOURCE, Operation.READ, image.getId(), image);
            return image;
        } else {
            accessControlService.checkPermission(user, Resource.SC_RESOURCE, Operation.CREATE, null, image);
        }
        return save(image, user);
    }

    private void evictFromCache(TenantId tenantId, List<ImageCacheKey> toEvict) {
        toEvict.forEach(this::evictETags);
        clusterService.broadcastToCore(TransportProtos.ToCoreNotificationMsg.newBuilder()
                .setResourceCacheInvalidateMsg(TransportProtos.ResourceCacheInvalidateMsg.newBuilder()
                        .setTenantIdMSB(tenantId.getId().getMostSignificantBits())
                        .setTenantIdLSB(tenantId.getId().getLeastSignificantBits())
                        .addAllKeys(toEvict.stream().map(ImageCacheKey::toProto).collect(Collectors.toList()))
                        .build())
                .build());
    }

}
