// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.telemetry;

import lombok.Data;
import com.sconnect.server.common.msg.ScMsg;

@Data
public class AggDeduplicationData {
    private final long ts;
    private final ScMsg msg;
}
