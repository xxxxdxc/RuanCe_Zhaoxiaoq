// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.resource;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.server.common.data.Dashboard;
import com.sconnect.server.common.data.HasImage;
import com.sconnect.server.common.data.ResourceExportData;
import com.sconnect.server.common.data.ResourceSubType;
import com.sconnect.server.common.data.ScImageDeleteResult;
import com.sconnect.server.common.data.ScResource;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.ScResourceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.widget.WidgetTypeDetails;
import com.sconnect.server.common.data.wl.WhiteLabeling;

import java.util.Collection;
import java.util.Set;

public interface ImageService {

    ScResourceInfo saveImage(ScResource image);

    ScResourceInfo saveImageInfo(ScResourceInfo imageInfo);

    ScResourceInfo getImageInfoByTenantIdAndKey(TenantId tenantId, String key);

    ScResourceInfo getImageInfoByTenantIdAndCustomerIdAndKey(TenantId tenantId, CustomerId customerId, String key);

    Set<String> getAllImageKeysByTenantId(TenantId tenantId);

    ScResourceInfo getPublicImageInfoByKey(String publicResourceKey);

    PageData<ScResourceInfo> getImagesByTenantId(TenantId tenantId, ResourceSubType imageSubType, PageLink pageLink);

    PageData<ScResourceInfo> getImagesByCustomerId(TenantId tenantId, CustomerId customerId, ResourceSubType imageSubType, PageLink pageLink);

    PageData<ScResourceInfo> getAllImagesByTenantId(TenantId tenantId, ResourceSubType imageSubType, PageLink pageLink);

    byte[] getImageData(TenantId tenantId, ScResourceId imageId);

    byte[] getImagePreview(TenantId tenantId, ScResourceId imageId);

    ResourceExportData exportImage(ScResourceInfo imageInfo);

    ScResource toImage(TenantId tenantId, CustomerId customerId, ResourceExportData imageData, boolean checkExisting);

    ScImageDeleteResult deleteImage(ScResourceInfo imageInfo, boolean force);

    String calculateImageEtag(byte[] imageData);

    ScResourceInfo findSystemOrTenantImageByEtag(TenantId tenantId, String etag);

    ScResourceInfo findSystemOrCustomerImageByEtag(TenantId tenantId, CustomerId customerId, String etag);

    boolean replaceBase64WithImageUrl(HasImage entity, String type);

    boolean replaceBase64WithImageUrl(WhiteLabeling whiteLabeling);

    boolean updateImagesUsage(Dashboard dashboard);

    boolean updateImagesUsage(WidgetTypeDetails widgetType);

    <T extends HasImage> T inlineImage(T entity);

    Collection<ScResourceInfo> getUsedImages(Dashboard dashboard);

    Collection<ScResourceInfo> getUsedImages(WidgetTypeDetails widgetTypeDetails);

    void inlineImageForEdge(HasImage entity);

    void inlineImagesForEdge(Dashboard dashboard);

    void inlineImagesForEdge(WidgetTypeDetails widgetTypeDetails);

    void inlineImagesForEdge(TenantId tenantId, JsonNode settings);

    ScResourceInfo createOrUpdateSystemImage(String resourceKey, byte[] data);

}
