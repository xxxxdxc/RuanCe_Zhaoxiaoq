// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class ScScriptExceptionTest {

    @Test
    void givenCompilationError_whenCheckingIsUnrecoverable_thenReturnsTrue() {
        // GIVEN
        var exception = new ScScriptException(null, ScScriptException.ErrorCode.COMPILATION, null, null);

        // WHEN-THEN
        assertThat(exception.isUnrecoverable()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(
            value = ScScriptException.ErrorCode.class,
            mode = EnumSource.Mode.EXCLUDE,
            names = "COMPILATION"
    )
    void givenRecoverableErrorCodes_whenCheckingIsUnrecoverable_thenReturnsFalse(ScScriptException.ErrorCode errorCode) {
        // GIVEN
        var exception = new ScScriptException(null, errorCode, null, null);

        // WHEN-THEN
        assertThat(exception.isUnrecoverable()).isFalse();
    }

}
