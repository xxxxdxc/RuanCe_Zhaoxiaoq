// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache;

public interface ScCacheTransaction<K, V> {

    void put(K key, V value);

    boolean commit();

    void rollback();

}
