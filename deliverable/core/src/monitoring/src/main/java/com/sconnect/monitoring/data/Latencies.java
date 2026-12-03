// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.monitoring.data;

public class Latencies {

    public static final String WS_CONNECT = "wsConnect";
    public static final String WS_SUBSCRIBE = "wsSubscribe";
    public static final String LOG_IN = "logIn";
    public static final String EDGEQUERY_QUERY = "edgeQueryQuery";

    public static String request(String key) {
        return String.format("%sRequest", key);
    }

    public static String wsUpdate(String key) {
        return String.format("%sWsUpdate", key);
    }

}
