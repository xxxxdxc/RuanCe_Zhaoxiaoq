// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.storage;

import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.server.gen.integration.UplinkMsg;

import java.util.List;

public interface EventStorage {

    void write(UplinkMsg msg, IntegrationCallback<Void> callback);

    List<UplinkMsg> readCurrentBatch();

    void discardCurrentBatch();

    void sleep();
}
