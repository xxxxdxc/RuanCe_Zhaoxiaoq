// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.calculatedField;

import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ScActor;
import com.sconnect.server.actors.ScActorId;
import com.sconnect.server.actors.ScEntityActorId;
import com.sconnect.server.actors.ScStringActorId;
import com.sconnect.server.actors.service.ContextBasedCreator;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;

public class CalculatedFieldManagerActorCreator extends ContextBasedCreator {

    private final TenantId tenantId;

    public CalculatedFieldManagerActorCreator(ActorSystemContext context, TenantId tenantId) {
        super(context);
        this.tenantId = tenantId;
    }

    @Override
    public ScActorId createActorId() {
        return new ScStringActorId("CFM|" + tenantId);
    }

    @Override
    public ScActor createActor() {
        return new CalculatedFieldManagerActor(context, tenantId);
    }

}
