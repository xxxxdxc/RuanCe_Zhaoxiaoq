// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.cloud;

/**
 * Tracks whether the current thread is replaying cloud-originated changes, so that writes made
 * while synchronising are not queued back to the cloud.
 */
public interface CloudSynchronizationManager {

    ThreadLocal<Boolean> getSync();

    boolean isSync();

}
