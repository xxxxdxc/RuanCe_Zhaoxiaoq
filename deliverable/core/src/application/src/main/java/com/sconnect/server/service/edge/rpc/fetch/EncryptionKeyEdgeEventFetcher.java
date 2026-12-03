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
import com.sconnect.server.common.data.encryptionkey.EncryptionKey;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.encryptionkey.EncryptionService;

import java.util.List;

@AllArgsConstructor
@Slf4j
public class EncryptionKeyEdgeEventFetcher extends BasePageableEdgeEventFetcher<EncryptionKey> {

    private final EncryptionService encryptionService;

    @Override
    PageData<EncryptionKey> fetchEntities(TenantId tenantId, Edge edge, PageLink pageLink) {
        EncryptionKey key = encryptionService.findByTenantId(tenantId);
        return new PageData<>(List.of(key), 1, 1, false);
    }

    @Override
    EdgeEvent constructEdgeEvent(TenantId tenantId, Edge edge, EncryptionKey entity) {
        return EdgeUtils.constructEdgeEvent(
                tenantId,
                edge.getId(),
                EdgeEventType.ENCRYPTION_KEY,
                EdgeEventActionType.ADDED,
                null,
                null
        );
    }

}
