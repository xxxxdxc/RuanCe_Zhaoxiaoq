// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api;

public interface IntegrationCallback<T> {

    void onSuccess(T msg);

    void onError(Throwable e);

}
