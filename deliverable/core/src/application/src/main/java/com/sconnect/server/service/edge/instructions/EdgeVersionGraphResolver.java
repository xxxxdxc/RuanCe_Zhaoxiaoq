// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.instructions;

import com.sconnect.common.util.ScVersionUtils;
import com.sconnect.server.common.data.EdgeUpgradeInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class EdgeVersionGraphResolver {

    private EdgeVersionGraphResolver() {
    }

    /**
     * Collapses a branching upgrade version graph into a single upgrade option per source version.
     * For each version the option with the highest {@code nextEdgeVersion} that is lower than or equal to the
     * given platform version is kept; if every option points to a newer version the source version becomes
     * terminal ({@code nextEdgeVersion == null}).
     */
    public static Map<String, EdgeUpgradeInfo> resolve(Map<String, List<EdgeUpgradeInfo>> versionGraph, String platformVersion) {
        String platform = ScVersionUtils.extractStartingDigits(platformVersion);
        Map<String, EdgeUpgradeInfo> resolved = new HashMap<>();
        for (var entry : versionGraph.entrySet()) {
            EdgeUpgradeInfo best = null;
            for (EdgeUpgradeInfo option : entry.getValue()) {
                String next = option.getNextEdgeVersion();
                // eligible only if next is present and lower than or equal to the platform version
                if (next == null || ScVersionUtils.compare(next, platform) > 0) {
                    continue;
                }
                // keep the option with the highest eligible nextEdgeVersion
                if (best == null || ScVersionUtils.compare(next, best.getNextEdgeVersion()) >= 0) {
                    best = option;
                }
            }
            resolved.put(entry.getKey(), best != null ? best : new EdgeUpgradeInfo(false, null));
        }
        return resolved;
    }
}
