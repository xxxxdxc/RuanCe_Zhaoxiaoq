// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport.activity;

public interface ActivityReportCallback<Key> {

    void onSuccess(Key key, long reportedTime);

    void onFailure(Key key, Throwable t);

}
