// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;

import com.sconnect.server.transport.lwm2m.server.model.LwM2MModelConfig;

import java.util.List;

public interface ScLwM2MModelConfigStore {
    List<LwM2MModelConfig> getAll();

    void put(LwM2MModelConfig modelConfig);

    void remove(String endpoint);
}
