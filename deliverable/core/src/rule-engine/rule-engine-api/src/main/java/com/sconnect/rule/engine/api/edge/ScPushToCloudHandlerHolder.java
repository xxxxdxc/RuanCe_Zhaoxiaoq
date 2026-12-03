// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.api.edge;

/**
 * Holds the {@link ScPushToCloudHandler} of the running process.
 * <p>
 * Rule nodes are created reflectively for every rule node actor, so they cannot be injected. The
 * edge runtime registers its handler once during startup instead.
 */
public final class ScPushToCloudHandlerHolder {

    private static volatile ScPushToCloudHandler handler;

    private ScPushToCloudHandlerHolder() {
    }

    public static void register(ScPushToCloudHandler pushToCloudHandler) {
        handler = pushToCloudHandler;
    }

    public static void unregister(ScPushToCloudHandler pushToCloudHandler) {
        if (handler == pushToCloudHandler) {
            handler = null;
        }
    }

    public static ScPushToCloudHandler get() {
        return handler;
    }

}
