// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors.ruleChain;

import lombok.Data;
import com.sconnect.server.actors.ScActorCtx;
import com.sconnect.server.actors.ScActorRef;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.rule.RuleNode;

/**
 * Created by ashvayka on 19.03.18.
 */
@Data
public final class RuleNodeCtx {
    private final TenantId tenantId;
    private final ScActorRef chainActor;
    private final ScActorRef selfActor;
    private RuleNode self;

    RuleNodeCtx(TenantId tenantId, ScActorCtx selfActor, RuleNode self) {
        this(tenantId, selfActor.getParentRef(), selfActor, self);
    }

    RuleNodeCtx(TenantId tenantId, ScActorRef chainActor, ScActorRef selfActor, RuleNode self) {
        this.tenantId = tenantId;
        this.chainActor = chainActor;
        this.selfActor = selfActor;
        this.self = self;
    }

}
