// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.security.model.token;

import com.sconnect.server.common.data.security.model.JwtToken;

import java.io.Serializable;

public record RawAccessJwtToken(String token) implements JwtToken, Serializable {

}
