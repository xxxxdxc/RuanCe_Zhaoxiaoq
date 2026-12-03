// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data;

import com.sconnect.server.common.data.debug.DebugSettings;

public interface HasDebugSettings {

    @Deprecated
    boolean isDebugMode();

    @Deprecated
    void setDebugMode(boolean debugMode);

    DebugSettings getDebugSettings();

    void setDebugSettings(DebugSettings debugSettings);

}
