// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;

import org.eclipse.leshan.server.security.SecurityStore;
import com.sconnect.server.transport.lwm2m.secure.ScLwM2MSecurityInfo;

public interface ScSecurityStore extends SecurityStore {

    ScLwM2MSecurityInfo getScLwM2MSecurityInfoByEndpoint(String endpoint);

}
