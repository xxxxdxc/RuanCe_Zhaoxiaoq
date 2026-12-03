// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.mobile;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.server.common.data.HomeDashboardInfo;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.mobile.app.MobileAppVersionInfo;
import com.sconnect.server.common.data.mobile.app.StoreInfo;


public record UserMobileInfo(User user,
                             StoreInfo storeInfo,
                             MobileAppVersionInfo versionInfo,
                             HomeDashboardInfo homeDashboardInfo,
                             JsonNode pages) {
}
