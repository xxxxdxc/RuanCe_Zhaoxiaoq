// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.fetch;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.secret.Secret;
import com.sconnect.server.dao.secret.SecretService;

@AllArgsConstructor
@Slf4j
public class SecretEdgeEventFetcher extends BasePageableEdgeEventFetcher<Secret> {

    private final SecretService secretService;

    @Override
    PageData<Secret> fetchEntities(TenantId tenantId, Edge edge, PageLink pageLink) {
        return secretService.findSecretsByTenantId(tenantId, pageLink);
    }

    @Override
    EdgeEvent constructEdgeEvent(TenantId tenantId, Edge edge, Secret entity) {
        return EdgeUtils.constructEdgeEvent(
                tenantId,
                edge.getId(),
                EdgeEventType.SECRET,
                EdgeEventActionType.ADDED,
                entity.getId(),
                null
        );
    }

}
