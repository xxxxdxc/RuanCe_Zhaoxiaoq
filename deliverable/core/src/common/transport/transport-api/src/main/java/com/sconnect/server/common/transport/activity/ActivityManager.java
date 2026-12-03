// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.activity;

public interface ActivityManager<Key, Metadata> {

    void onActivity(Key key, Metadata metadata, long activityTimeMillis);

    void onReportingPeriodEnd();

    long getLastRecordedTime(Key key);

}
