// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.security.auth;

import com.sconnect.server.common.data.id.UserId;

public interface TokenOutdatingService {

    boolean isOutdated(String token, UserId userId);

}
