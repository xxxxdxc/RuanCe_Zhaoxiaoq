// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.sync.versioncontrol;

import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.sync.versioncontrol.request.create.AutoVersionCreateConfig;

import java.util.HashMap;

public class AutoCommitSettings extends HashMap<EntityType, AutoVersionCreateConfig> {

    private static final long serialVersionUID = -5757067601838792059L;

}
