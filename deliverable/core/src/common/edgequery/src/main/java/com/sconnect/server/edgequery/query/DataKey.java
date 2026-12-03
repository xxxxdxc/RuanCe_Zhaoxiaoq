// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query;

import com.sconnect.server.common.data.query.EntityKeyType;

public record DataKey(EntityKeyType type, String key, Integer keyId) {

}
