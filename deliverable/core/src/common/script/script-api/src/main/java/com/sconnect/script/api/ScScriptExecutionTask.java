// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.Getter;
import lombok.RequiredArgsConstructor;


@RequiredArgsConstructor
public abstract class ScScriptExecutionTask {

    @Getter
    private final ListenableFuture<Object> resultFuture;

    public abstract void stop();
}
