// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.store;

import org.eclipse.leshan.server.security.NonUniqueSecurityInfoException;
import com.sconnect.server.transport.lwm2m.secure.ScLwM2MSecurityInfo;

public interface ScEditableSecurityStore extends ScSecurityStore {

    void put(ScLwM2MSecurityInfo scSecurityInfo) throws NonUniqueSecurityInfoException;

    void remove(String endpoint);

}
