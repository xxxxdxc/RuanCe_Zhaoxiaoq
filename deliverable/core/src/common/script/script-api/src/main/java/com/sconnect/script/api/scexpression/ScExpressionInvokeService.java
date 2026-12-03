// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import com.sconnect.script.api.ScriptInvokeService;
import com.sconnect.server.common.data.script.ScriptLanguage;

public interface ScExpressionInvokeService extends ScriptInvokeService {

    @Override
    default ScriptLanguage getLanguage() {
        return ScriptLanguage.SC_EXPRESSION;
    }

}
