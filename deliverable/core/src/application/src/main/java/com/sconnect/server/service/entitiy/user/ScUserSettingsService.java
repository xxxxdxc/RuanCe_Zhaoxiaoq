// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.user;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.server.common.data.id.DashboardId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.settings.UserDashboardAction;
import com.sconnect.server.common.data.settings.UserDashboardsInfo;
import com.sconnect.server.common.data.settings.UserSettings;
import com.sconnect.server.common.data.settings.UserSettingsType;

import java.util.List;

public interface ScUserSettingsService {

    void updateUserSettings(TenantId tenantId, UserId userId, UserSettingsType type, JsonNode settings);

    UserSettings saveUserSettings(TenantId tenantId, UserSettings userSettings);

    UserSettings findUserSettings(TenantId tenantId, UserId userId, UserSettingsType type);

    void deleteUserSettings(TenantId tenantId, UserId userId, UserSettingsType type, List<String> jsonPaths);

    UserDashboardsInfo findUserDashboardsInfo(TenantId tenantId, UserId id);

    UserDashboardsInfo reportUserDashboardAction(TenantId tenantId, UserId id, DashboardId dashboardId, UserDashboardAction action);
}
