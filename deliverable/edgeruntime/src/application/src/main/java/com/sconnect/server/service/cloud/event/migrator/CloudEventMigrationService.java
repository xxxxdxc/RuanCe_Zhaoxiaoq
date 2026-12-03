// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.event.migrator;

public interface CloudEventMigrationService {

    boolean isMigrationRequired();
    void migrateUnprocessedEventToKafka();

}
