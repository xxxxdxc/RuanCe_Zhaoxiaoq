// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.resource;

import com.sconnect.server.common.data.ResourceExportData;
import com.sconnect.server.common.data.ScImageDeleteResult;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.User;
import com.sconnect.server.dao.resource.ImageCacheKey;
import com.sconnect.server.service.security.model.SecurityUser;

public interface ScImageService {

    ScResourceInfo save(ScResource image, User user) throws Exception;

    ScResourceInfo save(ScResourceInfo imageInfo, ScResourceInfo oldImageInfo, User user);

    ScImageDeleteResult delete(ScResourceInfo imageInfo, User user, boolean force);

    String getETag(ImageCacheKey imageCacheKey);

    void putETag(ImageCacheKey imageCacheKey, String etag);

    void evictETags(ImageCacheKey imageCacheKey);

    ScResourceInfo importImage(ResourceExportData imageData, boolean checkExisting, SecurityUser user) throws Exception;

}
