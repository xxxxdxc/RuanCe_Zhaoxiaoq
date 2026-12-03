// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.agent.step;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import static com.sconnect.server.common.data.agent.step.AgentAppStepType.BACKUP_VOLUME_REMOVE;

@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class BackupVolumesRemoveStep extends AgentAppStep {

    @Override
    public AgentAppStepType getType() {
        return BACKUP_VOLUME_REMOVE;
    }
}
