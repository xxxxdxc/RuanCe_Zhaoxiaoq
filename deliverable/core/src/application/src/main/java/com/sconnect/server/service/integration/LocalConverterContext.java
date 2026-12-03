// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.integration;

import lombok.Data;
import com.sconnect.common.util.DonAsynchron;
import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.integration.api.IntegrationRateLimitService;
import com.sconnect.integration.api.converter.ConverterContext;
import com.sconnect.server.common.data.event.Event;
import com.sconnect.server.common.data.id.ConverterId;
import com.sconnect.server.common.data.id.TenantId;

import java.util.Optional;

@Data
public class LocalConverterContext implements ConverterContext {

    private final ConverterContextComponent ctx;
    private final TenantId tenantId;
    private final ConverterId converterId;

    @Override
    public String getServiceId() {
        return ctx.getServiceInfoProvider().getServiceId();
    }

    @Override
    public void saveEvent(Event event, IntegrationCallback<Void> callback) {
        DonAsynchron.withCallback(ctx.getEventService().saveAsync(event), res -> callback.onSuccess(null), callback::onError);
    }

    @Override
    public Optional<IntegrationRateLimitService> getRateLimitService() {
        return Optional.of(ctx.getRateLimitService());
    }
}
