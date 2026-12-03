// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.security.model;

import java.io.Serializable;

public interface JwtToken extends Serializable {

    String token();

}
