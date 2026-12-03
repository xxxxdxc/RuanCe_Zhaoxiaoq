// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.msg.queue;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The values of {@code service.type} have to survive the trip from the environment
 * file to {@link ServiceType}, otherwise a process starts with fewer beans than it
 * needs and only fails much later, in a way that looks like a configuration
 * problem instead of a naming problem.
 */
class ScServiceTypesTest {

    @Test
    void everyConfiguredValueResolvesToAServiceType() throws IllegalAccessException {
        for (Field field : ScServiceTypes.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != String.class) {
                continue;
            }
            String value = (String) field.get(null);
            assertThat(ServiceType.of(value))
                    .as("service.type=%s", value)
                    .isNotNull();
        }
    }

    @Test
    void monolithRunsEveryRole() {
        assertThat(ServiceType.of(ScServiceTypes.MONOLITH)).isEqualTo(ServiceType.SC_CORE);
    }

    @Test
    void legacyAliasesKeepWorking() {
        assertThat(ServiceType.of(ScServiceTypes.INTEGRATION)).isEqualTo(ServiceType.SC_INTEGRATION_EXECUTOR);
        assertThat(ServiceType.of(ScServiceTypes.VERSION_CONTROL_EXECUTOR)).isEqualTo(ServiceType.SC_VC_EXECUTOR);
    }

    @Test
    void transportValueIsCaseInsensitive() {
        assertThat(ServiceType.of("SC-Transport")).isEqualTo(ServiceType.SC_TRANSPORT);
    }

    @Test
    void unknownValueNamesThePropertyAndTheOptions() {
        assertThatThrownBy(() -> ServiceType.of("not-a-service"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("service.type");
    }

    @Test
    void emptyValueIsRejected() {
        assertThatThrownBy(() -> ServiceType.of(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("service.type");
    }

}
