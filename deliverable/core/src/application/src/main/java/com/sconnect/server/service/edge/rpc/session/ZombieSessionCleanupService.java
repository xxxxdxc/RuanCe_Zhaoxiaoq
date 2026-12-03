// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.session;

import com.sconnect.server.service.edge.rpc.session.manager.EdgeGrpcSessionManager;

public interface ZombieSessionCleanupService {

    void add(EdgeGrpcSessionManager session);
}
