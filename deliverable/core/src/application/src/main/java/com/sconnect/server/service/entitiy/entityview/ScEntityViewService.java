// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.entitiy.entityview;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.EntityView;
import com.sconnect.server.common.data.NameConflictStrategy;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.EntityViewId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleListener;
import com.sconnect.server.service.entitiy.SimpleScEntityService;
import com.sconnect.server.service.security.model.SecurityUser;

import java.util.List;

public interface ScEntityViewService extends SimpleScEntityService<EntityView>, ComponentLifecycleListener {

    EntityView save(EntityView entityView, List<EntityGroup> entityGroups, NameConflictStrategy nameConflictStrategy, SecurityUser user) throws Exception;

    void updateEntityViewAttributes(TenantId tenantId, EntityView savedEntityView, EntityView oldEntityView, User user) throws SconnectException;

    ListenableFuture<List<EntityView>> findEntityViewsByTenantIdAndEntityIdAsync(TenantId tenantId, EntityId entityId);

    ListenableFuture<List<EntityView>> findEntityViewsByTenantIdAndIdsAsync(TenantId tenantId, List<EntityViewId> entityViewIds);

}
