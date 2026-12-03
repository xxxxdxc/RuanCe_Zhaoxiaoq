// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql.device;

import org.springframework.data.domain.Pageable;
import com.sconnect.server.common.data.ProfileEntityIdInfo;
import com.sconnect.server.common.data.page.PageData;

import java.util.UUID;

public interface NativeProfileEntityRepository {

    PageData<ProfileEntityIdInfo> findProfileEntityIdInfos(Pageable pageable);

    PageData<ProfileEntityIdInfo> findProfileEntityIdInfosByTenantId(UUID tenantId, Pageable pageable);

}
