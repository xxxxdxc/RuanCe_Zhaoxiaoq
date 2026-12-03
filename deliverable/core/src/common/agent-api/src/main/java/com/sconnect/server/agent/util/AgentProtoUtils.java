// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.agent.util;

import com.sconnect.server.common.data.logexternal.LogChunk;

import java.util.ArrayList;

public final class AgentProtoUtils {

    private AgentProtoUtils() {}

    public static LogChunk fromProto(com.sconnect.server.gen.agent.v1.AgentLogChunk proto) {
        return new LogChunk(
                proto.getUnitId(),
                new ArrayList<>(proto.getLinesList()),
                proto.getDropped(),
                proto.getLastLineTs());
    }

}
