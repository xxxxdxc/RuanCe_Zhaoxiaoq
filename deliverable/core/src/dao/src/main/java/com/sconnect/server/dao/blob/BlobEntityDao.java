// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.blob;

import com.sconnect.server.common.data.blob.BlobEntity;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.TenantEntityDao;

/**
 * The Interface BlobEntityDao.
 *
 */
public interface BlobEntityDao extends Dao<BlobEntity>, TenantEntityDao<BlobEntity> {

    void cleanUpBlobEntities(long expTime);

    void migrateBlobEntities();

}
