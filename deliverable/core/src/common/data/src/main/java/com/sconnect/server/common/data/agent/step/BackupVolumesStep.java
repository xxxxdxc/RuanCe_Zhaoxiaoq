// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.agent.step;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.agent.step.state.BackupVolumesStepState;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class BackupVolumesStep extends StatefulStep<BackupVolumesStepState> {

    @JsonTypeInfo(use = JsonTypeInfo.Id.NONE)
    private BackupVolumesStepState state;

    @Override
    public AgentAppStepType getType() {
        return AgentAppStepType.BACKUP_VOLUME;
    }

}
