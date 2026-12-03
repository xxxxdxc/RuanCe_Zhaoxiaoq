// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.notification;

import com.sconnect.server.common.data.id.NotificationRuleId;
import com.sconnect.server.common.data.id.NotificationTargetId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.notification.rule.NotificationRule;
import com.sconnect.server.common.data.notification.rule.NotificationRuleInfo;
import com.sconnect.server.common.data.notification.rule.trigger.config.NotificationRuleTriggerType;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.Dao;
import com.sconnect.server.dao.ExportableEntityDao;

import java.util.List;

public interface NotificationRuleDao extends Dao<NotificationRule>, ExportableEntityDao<NotificationRuleId, NotificationRule> {

    PageData<NotificationRule> findByTenantIdAndPageLink(TenantId tenantId, PageLink pageLink);

    PageData<NotificationRuleInfo> findInfosByTenantIdAndPageLink(TenantId tenantId, PageLink pageLink);

    boolean existsByTenantIdAndTargetId(TenantId tenantId, NotificationTargetId targetId);

    List<NotificationRule> findByTenantIdAndTriggerTypeAndEnabled(TenantId tenantId, NotificationRuleTriggerType triggerType, boolean enabled);

    NotificationRuleInfo findInfoById(TenantId tenantId, NotificationRuleId id);

    void removeByTenantId(TenantId tenantId);

}
