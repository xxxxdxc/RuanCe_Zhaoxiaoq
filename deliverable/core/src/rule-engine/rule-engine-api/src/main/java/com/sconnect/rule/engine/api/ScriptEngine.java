// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.kv.KvEntry;
import com.sconnect.server.common.msg.ScMsg;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface ScriptEngine {

    ListenableFuture<List<ScMsg>> executeUpdateAsync(ScMsg msg);

    ListenableFuture<ScMsg> executeGenerateAsync(ScMsg prevMsg);

    ListenableFuture<Boolean> executeAttributesFilterAsync(Map<String, KvEntry> attributes);

    ListenableFuture<Boolean> executeFilterAsync(ScMsg msg);

    ListenableFuture<Set<String>> executeSwitchAsync(ScMsg msg);

    ListenableFuture<JsonNode> executeJsonAsync(ScMsg msg);

    ListenableFuture<String> executeToStringAsync(ScMsg msg);

    void destroy();

}
