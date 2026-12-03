// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.solutions.data.emulator;

import com.sconnect.server.service.solutions.data.definition.EmulatorDefinition;

public interface Emulator {

    void init(EmulatorDefinition emulatorDefinition);

}
