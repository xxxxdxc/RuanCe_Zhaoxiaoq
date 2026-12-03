// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.analytics.incoming.state;

import com.google.gson.JsonPrimitive;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

public class ScIntervalStateUtil {
    public static void assertEquals(BigDecimal expected, BigDecimal actual, String alias) {
        assertThat(actual).as(alias).isEqualTo(expected);
    }

    public static void doUpdateForValues(ScBaseIntervalState state, BigDecimal ... values) {
        for (BigDecimal value : values) {
            state.doUpdate(new JsonPrimitive(value));
        }
    }
}
