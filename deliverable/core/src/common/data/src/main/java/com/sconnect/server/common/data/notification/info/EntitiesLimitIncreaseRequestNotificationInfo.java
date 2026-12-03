// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.notification.info;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.EntityType;

import java.util.Map;

import static com.sconnect.server.common.data.util.CollectionsUtil.mapOf;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EntitiesLimitIncreaseRequestNotificationInfo implements NotificationInfo {

    private EntityType entityType;
    private String userEmail;
    private String increaseLimitActionLabel;
    private String increaseLimitLink;
    private String baseUrl;

    @Override
    public Map<String, String> getTemplateData() {
        return mapOf(
                "entityType", entityType.getNormalName(),
                "userEmail", userEmail,
                "increaseLimitActionLabel", increaseLimitActionLabel,
                "increaseLimitLink", increaseLimitLink,
                "baseUrl", baseUrl
        );
    }
}
