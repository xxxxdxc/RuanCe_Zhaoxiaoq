// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.encryptionkey;

import com.sconnect.server.common.data.encryptionkey.EncryptionKey;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.Dao;

public interface EncryptionKeyDao extends Dao<EncryptionKey> {

    EncryptionKey findByTenantId(TenantId tenantId);

    void deleteByTenantId(TenantId tenantId);

}
