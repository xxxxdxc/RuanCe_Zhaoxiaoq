// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.rpc;

import com.sconnect.server.gen.integration.ConverterConfigurationProto;
import com.sconnect.server.gen.integration.DeviceDownlinkDataProto;
import com.sconnect.server.gen.integration.IntegrationConfigurationProto;

import java.util.function.Consumer;

public interface IntegrationRpcClient {

    void connect(String integrationKey, String integrationSecret, String serviceId, Consumer<IntegrationConfigurationProto> onIntegrationUpdate,
                 Consumer<ConverterConfigurationProto> onConverterUpdate, Consumer<DeviceDownlinkDataProto> onDownlink, Consumer<Exception> onError);

    void disconnect() throws InterruptedException;

    void handleMsgs() throws InterruptedException;

}
