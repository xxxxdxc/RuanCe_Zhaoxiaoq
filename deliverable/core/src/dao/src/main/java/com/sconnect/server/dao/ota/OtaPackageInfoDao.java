// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.ota;

import com.sconnect.server.common.data.OtaPackageInfo;
import com.sconnect.server.common.data.id.DeviceProfileId;
import com.sconnect.server.common.data.id.OtaPackageId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.ota.OtaPackageType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;

import java.util.UUID;

public interface OtaPackageInfoDao extends Dao<OtaPackageInfo> {

    PageData<OtaPackageInfo> findOtaPackageInfoByTenantId(TenantId tenantId, PageLink pageLink);

    PageData<OtaPackageInfo> findOtaPackageInfoByTenantIdAndDeviceProfileIdAndTypeAndHasData(TenantId tenantId, DeviceProfileId deviceProfileId, OtaPackageType otaPackageType, PageLink pageLink);

    boolean isOtaPackageUsed(OtaPackageId otaPackageId, OtaPackageType otaPackageType, DeviceProfileId deviceProfileId);

    OtaPackageInfo findOtaPackageInfoByDeviceIdAndType(UUID deviceId, OtaPackageType type);

    PageData<OtaPackageInfo> findOtaPackageInfosByGroupIdAndHasData(UUID deviceGroupId, OtaPackageType type, PageLink pageLink);
}
