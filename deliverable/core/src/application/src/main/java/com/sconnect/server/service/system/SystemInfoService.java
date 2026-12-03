// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.system;

import com.sconnect.server.common.data.FeaturesInfo;
import com.sconnect.server.common.data.SystemInfo;

public interface SystemInfoService {

    SystemInfo getSystemInfo();

    FeaturesInfo getFeaturesInfo();

}
