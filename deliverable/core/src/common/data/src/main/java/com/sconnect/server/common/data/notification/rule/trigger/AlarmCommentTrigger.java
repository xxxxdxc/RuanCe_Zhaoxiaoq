// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.notification.rule.trigger;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmComment;
import com.sconnect.server.common.data.audit.ActionType;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.notification.rule.trigger.config.NotificationRuleTriggerType;

import java.io.Serial;

@Data
@Builder
public class AlarmCommentTrigger implements NotificationRuleTrigger {

    @Serial
    private static final long serialVersionUID = -8614770559491757202L;

    private final TenantId tenantId;
    private final AlarmComment comment;
    private final Alarm alarm;
    private final ActionType actionType;
    private final User user;

    @Override
    public NotificationRuleTriggerType getType() {
        return NotificationRuleTriggerType.ALARM_COMMENT;
    }

    @Override
    public EntityId getOriginatorEntityId() {
        return alarm.getId();
    }

}
