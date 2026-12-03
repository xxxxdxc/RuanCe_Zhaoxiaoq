// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.rpc;

import com.sconnect.server.gen.edge.v1.UplinkMsg;

public interface GrpcClientManager {

    void sendUplinkMsg(UplinkMsg msg);
    void establishRpcConnection();
    boolean isConnected();

}
