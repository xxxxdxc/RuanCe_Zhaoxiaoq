// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.model;

import lombok.Data;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Data
public class ParametersAnalyzeResult {
    Set<String> pathPostParametersAdd;
    Set<String> pathPostParametersDel;

    public ParametersAnalyzeResult() {
        this.pathPostParametersAdd = ConcurrentHashMap.newKeySet();
        this.pathPostParametersDel = ConcurrentHashMap.newKeySet();
    }
}
