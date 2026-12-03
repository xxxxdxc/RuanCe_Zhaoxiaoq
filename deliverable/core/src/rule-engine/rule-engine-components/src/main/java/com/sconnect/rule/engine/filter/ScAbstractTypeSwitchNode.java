// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.filter;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.rule.engine.api.EmptyNodeConfiguration;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.msg.ScMsg;

@Slf4j
public abstract class ScAbstractTypeSwitchNode implements ScNode {

    private EmptyNodeConfiguration config;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.config = ScNodeUtils.convert(configuration, EmptyNodeConfiguration.class);
    }

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) throws ScNodeException {
        ctx.tellNext(msg, getRelationType(ctx, msg.getOriginator()));
    }

    protected abstract String getRelationType(ScContext ctx, EntityId originator) throws ScNodeException;

}
