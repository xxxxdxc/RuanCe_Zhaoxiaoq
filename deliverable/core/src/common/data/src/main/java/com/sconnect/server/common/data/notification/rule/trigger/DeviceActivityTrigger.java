// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.notification.rule.trigger;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.notification.rule.trigger.config.NotificationRuleTriggerType;

@Data
@Builder
public class DeviceActivityTrigger implements NotificationRuleTrigger {

    private final TenantId tenantId;
    private final CustomerId customerId;
    private final DeviceId deviceId;
    private final boolean active;

    private final String deviceName;
    private final String deviceType;
    private final String deviceLabel;

    @Override
    public EntityId getOriginatorEntityId() {
        return deviceId;
    }

    @Override
    public NotificationRuleTriggerType getType() {
        return NotificationRuleTriggerType.DEVICE_ACTIVITY;
    }

}
