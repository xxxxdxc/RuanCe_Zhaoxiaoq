// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.ota;

import com.sconnect.server.common.data.OtaPackage;
import com.sconnect.server.common.data.id.OtaPackageId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.ExportableEntityDao;
import com.sconnect.server.dao.TenantEntityWithDataDao;

import java.util.UUID;

public interface OtaPackageDao extends Dao<OtaPackage>, TenantEntityWithDataDao, ExportableEntityDao<OtaPackageId, OtaPackage> {

    Long sumDataSizeByTenantId(TenantId tenantId);

    OtaPackage findOtaPackageByTenantIdAndTitleAndVersion(TenantId tenantId, String title, String version);

    Long getDataOidById(UUID id);

    Integer unlinkLargeObject(Long dataOid);

}
