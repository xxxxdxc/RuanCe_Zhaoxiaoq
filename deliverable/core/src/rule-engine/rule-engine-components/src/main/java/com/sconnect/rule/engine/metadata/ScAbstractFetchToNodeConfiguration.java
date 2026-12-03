// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import lombok.Data;
import com.sconnect.rule.engine.util.ScMsgSource;

@Data
public abstract class ScAbstractFetchToNodeConfiguration {

    private ScMsgSource fetchTo;

}
