// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.mobile;

import com.sconnect.server.common.data.id.MobileAppBundleId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.mobile.bundle.MobileAppBundle;
import com.sconnect.server.common.data.mobile.bundle.MobileAppBundleInfo;
import com.sconnect.server.common.data.mobile.bundle.MobileAppBundleOauth2Client;
import com.sconnect.server.common.data.oauth2.PlatformType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

import java.util.List;

public interface MobileAppBundleDao extends Dao<MobileAppBundle> {

    MobileAppBundle findPolicyInfoByPkgNameAndPlatform(TenantId tenantId, String pkgName, PlatformType platform);

    PageData<MobileAppBundleInfo> findInfosByTenantId(TenantId tenantId, PageLink pageLink);

    MobileAppBundleInfo findInfoById(TenantId tenantId, MobileAppBundleId mobileAppBundleId);

    List<MobileAppBundleOauth2Client> findOauth2ClientsByMobileAppBundleId(TenantId tenantId, MobileAppBundleId mobileAppBundleId);

    void addOauth2Client(TenantId tenantId, MobileAppBundleOauth2Client mobileAppBundleOauth2Client);

    void removeOauth2Client(TenantId tenantId, MobileAppBundleOauth2Client mobileAppBundleOauth2Client);

    MobileAppBundle findByPkgNameAndPlatform(TenantId tenantId, String pkgName, PlatformType platform);

    void deleteByTenantId(TenantId tenantId);

}
