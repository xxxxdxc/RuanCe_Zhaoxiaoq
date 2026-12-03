// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.util;

import com.sconnect.server.common.data.ObjectType;
import com.sconnect.server.common.data.edgequery.EdgeQueryObject;
import com.sconnect.server.common.data.edgequery.EdgeQueryObjectKey;

public interface EdgeQueryMapper {

    <T extends EdgeQueryObject> byte[] serialize(T value);

    EdgeQueryObject deserialize(ObjectType type, byte[] bytes, boolean onlyKey);

    <T extends EdgeQueryObject> EdgeQueryObjectKey getKey(T object);

}
