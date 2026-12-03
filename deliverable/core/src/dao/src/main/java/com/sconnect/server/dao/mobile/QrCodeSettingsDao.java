// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.mobile;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.mobile.qrCodeSettings.QrCodeSettings;
import com.sconnect.server.dao.Dao;


public interface QrCodeSettingsDao extends Dao<QrCodeSettings> {

    QrCodeSettings findByTenantId(TenantId tenantId);

    void removeByTenantId(TenantId tenantId);
}
