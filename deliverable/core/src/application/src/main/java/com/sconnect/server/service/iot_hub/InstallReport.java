// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.iot_hub;

public record InstallReport(String tenantHash, String userHash, String scVersion, String edition) {
}
