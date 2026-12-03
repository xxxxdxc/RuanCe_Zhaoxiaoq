// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.subscription;

import lombok.Data;
import com.sconnect.server.common.data.kv.ReadTsKvQuery;
import com.sconnect.server.service.ws.telemetry.cmd.v2.AggKey;

@Data
public class ReadTsKvQueryInfo {

    private final AggKey key;
    private final ReadTsKvQuery query;
    private final boolean previous;

}
