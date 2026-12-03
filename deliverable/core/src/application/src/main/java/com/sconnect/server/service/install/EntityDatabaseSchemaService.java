// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.install;

public interface EntityDatabaseSchemaService extends DatabaseSchemaService {

    void createOrUpdateDeviceInfoView(boolean activityStateInTelemetry);

    void createOrUpdateViewsAndFunctions() throws Exception;

    void generateClusterIdIfNotExist();

}
