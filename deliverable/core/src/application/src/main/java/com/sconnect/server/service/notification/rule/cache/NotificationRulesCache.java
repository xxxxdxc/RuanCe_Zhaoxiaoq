// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.notification.rule.cache;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.notification.rule.NotificationRule;
import com.sconnect.server.common.data.notification.rule.trigger.config.NotificationRuleTriggerType;

import java.util.List;

public interface NotificationRulesCache {

    List<NotificationRule> getEnabled(TenantId tenantId, NotificationRuleTriggerType triggerType);

}
