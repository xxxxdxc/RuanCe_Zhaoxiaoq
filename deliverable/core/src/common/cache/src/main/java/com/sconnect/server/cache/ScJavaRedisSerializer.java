// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache;

import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;

public class ScJavaRedisSerializer<K, V> implements ScRedisSerializer<K, V> {

    final RedisSerializer<Object> serializer = RedisSerializer.java();

    @Override
    public byte[] serialize(V value) throws SerializationException {
        return serializer.serialize(value);
    }

    @Override
    public V deserialize(K key, byte[] bytes) throws SerializationException {
        return (V) serializer.deserialize(bytes);
    }

}
