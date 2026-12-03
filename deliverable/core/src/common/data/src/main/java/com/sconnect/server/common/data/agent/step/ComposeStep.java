// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.agent.step;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.agent.step.state.ComposeStepState;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ComposeStep extends ComposeServicesStep<ComposeStepState> {

    @JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
    private ComposeStepState state;

    @Override
    public AgentAppStepType getType() {
        return AgentAppStepType.COMPOSE;
    }

    @Override
    protected boolean includeCompose() {
        return true;
    }
}
