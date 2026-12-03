// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.profile;

import lombok.Getter;
import com.sconnect.server.common.data.device.profile.AlarmConditionFilterKey;
import com.sconnect.server.common.data.device.profile.AlarmConditionKeyType;

import java.util.Set;

@Deprecated
class SnapshotUpdate {

    @Getter
    private final AlarmConditionKeyType type;
    @Getter
    private final Set<AlarmConditionFilterKey> keys;

    SnapshotUpdate(AlarmConditionKeyType type, Set<AlarmConditionFilterKey> keys) {
        this.type = type;
        this.keys = keys;
    }

    boolean hasUpdate(){
        return !keys.isEmpty();
    }
}
