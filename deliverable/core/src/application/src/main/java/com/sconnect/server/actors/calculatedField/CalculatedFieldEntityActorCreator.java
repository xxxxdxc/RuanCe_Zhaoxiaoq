// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ScActor;
import com.sconnect.server.actors.ScActorId;
import com.sconnect.server.actors.ScCalculatedFieldEntityActorId;
import com.sconnect.server.actors.ScEntityActorId;
import com.sconnect.server.actors.device.DeviceActor;
import com.sconnect.server.actors.service.ContextBasedCreator;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;

public class CalculatedFieldEntityActorCreator extends ContextBasedCreator {

    private final TenantId tenantId;
    private final EntityId entityId;

    public CalculatedFieldEntityActorCreator(ActorSystemContext context, TenantId tenantId, EntityId entityId) {
        super(context);
        this.tenantId = tenantId;
        this.entityId = entityId;
    }

    @Override
    public ScActorId createActorId() {
        return new ScCalculatedFieldEntityActorId(entityId);
    }

    @Override
    public ScActor createActor() {
        return new CalculatedFieldEntityActor(context, tenantId, entityId);
    }

}
