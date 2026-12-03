// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.wl;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.wl.WhiteLabeling;
import com.sconnect.server.common.data.wl.WhiteLabelingType;
import com.sconnect.server.dao.TenantEntityDao;
import com.sconnect.server.dao.model.sql.WhiteLabelingCompositeKey;

import java.util.List;
import java.util.Set;

public interface WhiteLabelingDao extends TenantEntityDao<WhiteLabeling> {

    WhiteLabeling save(TenantId tenantId, WhiteLabeling whiteLabeling);

    WhiteLabeling findById(TenantId tenantId, WhiteLabelingCompositeKey key);

    WhiteLabeling findByDomainAndType(TenantId tenantId, String domain, WhiteLabelingType type);

    void removeById(TenantId tenantId, WhiteLabelingCompositeKey key);

    List<WhiteLabeling> findByTenantAndImageLink(TenantId tenantId, String imageUrl, int limit);

    List<WhiteLabeling> findByImageLink(String imageUrl, int limit);

    PageData<WhiteLabeling> findAllByType(PageLink pageLink, Set<WhiteLabelingType> types);

}
