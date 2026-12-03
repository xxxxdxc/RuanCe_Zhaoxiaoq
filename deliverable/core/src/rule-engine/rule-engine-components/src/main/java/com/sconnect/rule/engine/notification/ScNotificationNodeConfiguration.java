// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.notification;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.sconnect.rule.engine.api.NodeConfiguration;
import com.sconnect.server.common.data.id.NotificationTemplateId;

import java.util.List;
import java.util.UUID;

@Data
public class ScNotificationNodeConfiguration implements NodeConfiguration<ScNotificationNodeConfiguration> {

    @NotEmpty
    private List<UUID> targets;
    @NotNull
    private NotificationTemplateId templateId;

    @Override
    public ScNotificationNodeConfiguration defaultConfiguration() {
        return new ScNotificationNodeConfiguration();
    }

}
