// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.latest;

import lombok.Data;

import java.util.concurrent.TimeUnit;

@Data
public abstract class ScAbstractLatestNodeConfiguration {

    private ParentEntitiesQuery parentEntitiesQuery;

    private TimeUnit periodTimeUnit;
    private int periodValue;

    private String outMsgType;

}
