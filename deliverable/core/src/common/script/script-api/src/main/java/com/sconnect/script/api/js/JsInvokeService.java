// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.script.api.js;

import com.sconnect.script.api.ScriptInvokeService;
import com.sconnect.server.common.data.script.ScriptLanguage;

public interface JsInvokeService extends ScriptInvokeService {

    @Override
    default ScriptLanguage getLanguage() {
        return ScriptLanguage.JS;
    }
    
}
