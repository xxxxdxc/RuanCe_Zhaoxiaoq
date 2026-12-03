// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.rpc;

import com.sconnect.rule.engine.api.RuleEngineRpcService;
import com.sconnect.server.common.msg.rpc.FromDeviceRpcResponse;

/**
 * Created by ashvayka on 16.04.18.
 */
public interface ScRuleEngineDeviceRpcService extends RuleEngineRpcService {

    /**
     * Handles the RPC response from the Device Actor (Transport).
     *
     * @param response the RPC response
     */
    void processRpcResponseFromDevice(FromDeviceRpcResponse response);
}
