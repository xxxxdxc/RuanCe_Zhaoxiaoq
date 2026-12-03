// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.sql.encryptionkey;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.encryptionkey.EncryptionKey;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.dao.DaoUtil;
import com.sconnect.server.dao.encryptionkey.EncryptionKeyDao;
import com.sconnect.server.dao.model.sql.EncryptionKeyEntity;
import com.sconnect.server.dao.sql.JpaAbstractDao;
import com.sconnect.server.dao.util.SqlDao;

import java.util.UUID;

@Slf4j
@SqlDao
@Component
public class JpaEncryptionKeyDao extends JpaAbstractDao<EncryptionKeyEntity, EncryptionKey> implements EncryptionKeyDao {

    @Autowired
    private EncryptionKeyRepository encryptionKeyRepository;

    @Override
    public EncryptionKey findByTenantId(TenantId tenantId) {
        return DaoUtil.getData(encryptionKeyRepository.findByTenantId(tenantId.getId()));
    }

    @Override
    public void deleteByTenantId(TenantId tenantId) {
        encryptionKeyRepository.deleteByTenantId(tenantId.getId());
    }

    @Override
    protected Class<EncryptionKeyEntity> getEntityClass() {
        return EncryptionKeyEntity.class;
    }

    @Override
    protected JpaRepository<EncryptionKeyEntity, UUID> getRepository() {
        return encryptionKeyRepository;
    }

}
