// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.subscription;

import lombok.AllArgsConstructor;

@AllArgsConstructor
public class ScEntityUpdatesInfo {

    volatile long attributesUpdateTs;
    volatile long timeSeriesUpdateTs;

    public ScEntityUpdatesInfo(long ts) {
        this.attributesUpdateTs = ts;
        this.timeSeriesUpdateTs = ts;
    }
}
