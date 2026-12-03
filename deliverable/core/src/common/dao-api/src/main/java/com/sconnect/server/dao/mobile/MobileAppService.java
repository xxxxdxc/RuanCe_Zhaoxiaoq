// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.mobile;

import com.sconnect.server.common.data.id.MobileAppBundleId;
import com.sconnect.server.common.data.id.MobileAppId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.mobile.app.MobileApp;
import com.sconnect.server.common.data.oauth2.PlatformType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.entity.EntityDaoService;

public interface MobileAppService extends EntityDaoService {

    MobileApp saveMobileApp(TenantId tenantId, MobileApp mobileApp);

    MobileApp findMobileAppById(TenantId tenantId, MobileAppId mobileAppId);

    PageData<MobileApp> findMobileAppsByTenantId(TenantId tenantId, PlatformType platformType, PageLink pageLink);

    MobileApp findByBundleIdAndPlatformType(TenantId tenantId, MobileAppBundleId mobileAppBundleId, PlatformType platformType);

    MobileApp findMobileAppByPkgNameAndPlatformType(String pkgName, PlatformType platform);

    void deleteMobileAppById(TenantId tenantId, MobileAppId mobileAppId);

}
