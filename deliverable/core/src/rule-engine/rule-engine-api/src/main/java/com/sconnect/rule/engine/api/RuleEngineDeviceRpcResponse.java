// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.rpc.RpcError;

import java.util.Optional;

/**
 * Created by ashvayka on 02.04.18.
 */
@Data
@Builder
public final class RuleEngineDeviceRpcResponse {

    private final DeviceId deviceId;
    private final int requestId;
    private final Optional<String> response;
    private final Optional<RpcError> error;

}
