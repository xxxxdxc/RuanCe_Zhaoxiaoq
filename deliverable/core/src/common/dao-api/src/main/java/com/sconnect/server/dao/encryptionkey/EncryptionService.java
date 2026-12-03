// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.encryptionkey;

import com.sconnect.server.common.data.SecretType;
import com.sconnect.server.common.data.encryptionkey.EncryptionKey;
import com.sconnect.server.common.data.id.TenantId;

public interface EncryptionService {

    void createEncryptionKey(TenantId tenantId);

    byte[] encrypt(TenantId tenantId, SecretType secretType, byte[] value);

    String decryptToString(TenantId tenantId, SecretType secretType, byte[] encryptedValue);

    void save(TenantId tenantId, EncryptionKey encryptionKey);

    void deleteEncryptionKeyByTenantId(TenantId tenantId);

    EncryptionKey findByTenantId(TenantId tenantId);

}
