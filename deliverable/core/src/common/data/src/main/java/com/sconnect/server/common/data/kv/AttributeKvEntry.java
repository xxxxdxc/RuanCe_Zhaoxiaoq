// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.kv;

import com.sconnect.server.common.data.HasVersion;

/**
 * @author Andrew Shvayka
 */
public interface AttributeKvEntry extends KvEntry, HasVersion {

    long getLastUpdateTs();

}
