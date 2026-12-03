// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query;

import com.sconnect.server.common.data.query.EntityKeyValueType;
import com.sconnect.server.common.data.query.KeyFilterPredicate;

public record EdgeQueryFilter(DataKey key, EntityKeyValueType valueType, KeyFilterPredicate predicate) {

}
