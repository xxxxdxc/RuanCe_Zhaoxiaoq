// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.transform;

public interface ScMsgCallbackWrapper {

    void onSuccess();

    void onFailure(Throwable t);
}
