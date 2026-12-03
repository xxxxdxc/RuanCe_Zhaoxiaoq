// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.utils;

import lombok.extern.slf4j.Slf4j;
import com.sconnect.edge.rpc.EdgeVersionComparator;
import com.sconnect.server.gen.edge.v1.EdgeVersion;

@Slf4j
public final class EdgeVersionUtils {

    public static boolean isEdgeVersionOlderThan(EdgeVersion currentVersion, EdgeVersion requiredVersion) {
        return EdgeVersionComparator.INSTANCE.compare(currentVersion, requiredVersion) < 0;
    }

}
