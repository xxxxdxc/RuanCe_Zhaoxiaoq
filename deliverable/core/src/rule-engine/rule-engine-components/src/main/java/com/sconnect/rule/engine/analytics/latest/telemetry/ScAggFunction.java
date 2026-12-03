// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest.telemetry;

import com.google.gson.JsonElement;
import com.sconnect.server.common.data.kv.KvEntry;

import java.util.Optional;

public interface ScAggFunction {

    void update(Optional<KvEntry> entry, double defaultValue);

    Optional<JsonElement> result();

    default boolean fetchAttrValue() { return true; }

}
