// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.notification;

import com.sconnect.server.common.data.notification.rule.NotificationRule;
import com.sconnect.server.common.data.notification.rule.trigger.NotificationRuleTrigger;

public interface NotificationDeduplicationService {

    boolean alreadyProcessed(NotificationRuleTrigger trigger);

    boolean alreadyProcessed(NotificationRuleTrigger trigger, NotificationRule rule);

}
