// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.device;

import com.sconnect.server.actors.ActorSystemContext;
import com.sconnect.server.actors.ScActor;
import com.sconnect.server.actors.ScActorId;
import com.sconnect.server.actors.ScEntityActorId;
import com.sconnect.server.actors.service.ContextBasedCreator;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.TenantId;

public class DeviceActorCreator extends ContextBasedCreator {

    private final TenantId tenantId;
    private final DeviceId deviceId;

    public DeviceActorCreator(ActorSystemContext context, TenantId tenantId, DeviceId deviceId) {
        super(context);
        this.tenantId = tenantId;
        this.deviceId = deviceId;
    }

    @Override
    public ScActorId createActorId() {
        return new ScEntityActorId(deviceId);
    }

    @Override
    public ScActor createActor() {
        return new DeviceActor(context, tenantId, deviceId);
    }

}
