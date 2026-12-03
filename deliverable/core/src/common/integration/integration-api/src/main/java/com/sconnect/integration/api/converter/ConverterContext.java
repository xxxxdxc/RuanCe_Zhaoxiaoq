// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.converter;

import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.integration.api.IntegrationRateLimitService;
import com.sconnect.server.common.data.event.Event;

import java.util.Optional;

public interface ConverterContext {

    /**
     * Returns current server address that is used mostly for logging.
     *
     * @return server address
     */
    String getServiceId();

    /**
     * Saves event to SConnect based on provided type and body on behalf of the converter
     */
    void saveEvent(Event event, IntegrationCallback<Void> callback);

    Optional<IntegrationRateLimitService> getRateLimitService();
}
