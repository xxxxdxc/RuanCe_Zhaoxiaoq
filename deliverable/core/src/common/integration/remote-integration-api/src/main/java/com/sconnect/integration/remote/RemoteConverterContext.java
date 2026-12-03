// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.remote;

import com.google.protobuf.ByteString;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.integration.api.IntegrationCallback;
import com.sconnect.integration.api.IntegrationRateLimitService;
import com.sconnect.integration.api.converter.ConverterContext;
import com.sconnect.integration.storage.EventStorage;
import com.sconnect.server.common.data.JavaSerDesUtil;
import com.sconnect.server.common.data.event.Event;
import com.sconnect.server.gen.integration.ScEventProto;
import com.sconnect.server.gen.integration.ScEventSource;
import com.sconnect.server.gen.integration.UplinkMsg;

import java.util.Optional;

@Data
@Slf4j
public class RemoteConverterContext implements ConverterContext {

    private final EventStorage eventStorage;
    private final boolean isUplink;
    private final String clientId;
    private final int port;

    @Override
    public String getServiceId() {
        return "[" + clientId + ":" + port + "]";
    }

    @Override
    public void saveEvent(Event event, IntegrationCallback<Void> callback) {
        ScEventSource source;
        if (isUplink) {
            source = ScEventSource.UPLINK_CONVERTER;
        } else {
            source = ScEventSource.DOWNLINK_CONVERTER;
        }
        eventStorage.write(UplinkMsg.newBuilder()
                .addEventsData(ScEventProto.newBuilder()
                        .setSource(source)
                        .setEvent(ByteString.copyFrom(JavaSerDesUtil.encode(event)))
                        .build()
                ).build(), callback);
    }

    @Override
    public Optional<IntegrationRateLimitService> getRateLimitService() {
        return Optional.empty();
    }
}
