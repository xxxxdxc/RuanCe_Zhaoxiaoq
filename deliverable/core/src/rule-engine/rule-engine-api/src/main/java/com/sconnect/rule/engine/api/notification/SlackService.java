// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api.notification;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.notification.targets.slack.SlackConversation;
import com.sconnect.server.common.data.notification.targets.slack.SlackConversationType;
import com.sconnect.server.common.data.notification.targets.slack.SlackFile;

import java.util.List;

public interface SlackService {

    void sendMessage(TenantId tenantId, String token, String conversationId, String message);

    void sendMessage(TenantId tenantId, String token, String conversationId, String message, List<SlackFile> files);

    List<SlackConversation> listConversations(TenantId tenantId, String token, SlackConversationType conversationType);

    String getToken(TenantId tenantId);

}
