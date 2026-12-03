// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.msg.queue;

import lombok.AccessLevel;
import lombok.Data;
import lombok.Getter;
import lombok.ToString;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;
import com.sconnect.server.common.msg.ScActorMsg;

import java.util.Set;

/**
 * @author Andrew Shvayka
 */
@Data
public final class PartitionChangeMsg implements ScActorMsg {

    private final ServiceType serviceType;

    @Getter(AccessLevel.NONE)
    @ToString.Exclude
    private final Set<TenantId> affectedTenants;

    private PartitionChangeMsg(ServiceType serviceType, Set<TenantId> affectedTenants) {
        this.serviceType = serviceType;
        this.affectedTenants = affectedTenants;
    }

    public static PartitionChangeMsg forAllTenants(ServiceType serviceType) {
        return new PartitionChangeMsg(serviceType, null);
    }

    public static PartitionChangeMsg forTenants(ServiceType serviceType, Set<TenantId> affectedTenants) {
        return new PartitionChangeMsg(serviceType, Set.copyOf(affectedTenants));
    }

    /**
     * @return {@code true} if every tenant actor must receive this message
     */
    public boolean isForAllTenants() {
        return affectedTenants == null;
    }

    public boolean isAffected(TenantId tenantId) {
        return affectedTenants == null || affectedTenants.contains(tenantId);
    }

    @Override
    public MsgType getMsgType() {
        return MsgType.PARTITION_CHANGE_MSG;
    }
}
