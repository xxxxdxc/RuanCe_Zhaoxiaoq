// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.notification;

import com.sconnect.server.common.data.notification.rule.trigger.NotificationRuleTrigger;

public interface NotificationRuleProcessor {

    void process(NotificationRuleTrigger trigger);

}
