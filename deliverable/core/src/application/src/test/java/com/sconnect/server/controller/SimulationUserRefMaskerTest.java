// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.service.security.model.SecurityUser;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * S1R-03 开发者自有单测（非 QA 冻结资产）：{@link SimulationUserRefMasker} 的
 * userRef 脱敏标识性质——稳定、格式受控、不可逆推邮箱、不同账号互不碰撞。
 *
 * <p>run.sh 属 QA 冻结清单文件（r3 版），本类不登记进 module_tests，按约定以显式
 * {@code mvn -Dtest=SimulationUserRefMaskerTest} 运行，登记提议随 PR 记录移交。
 */
class SimulationUserRefMaskerTest {

    private static final String EMAIL = "engineer@sconnect-demo.invalid";

    private SecurityUser userWithEmail(String email) {
        SecurityUser user = new SecurityUser(new UserId(UUID.randomUUID()));
        user.setEmail(email);
        return user;
    }

    @Test
    void refIsDeterministicForTheSameUser() {
        SecurityUser user = userWithEmail(EMAIL);

        assertThat(SimulationUserRefMasker.of(user))
                .isEqualTo(SimulationUserRefMasker.of(userWithEmail(EMAIL)));
    }

    @Test
    void refHasTheControlledMaskedFormat() {
        assertThat(SimulationUserRefMasker.of(userWithEmail(EMAIL)))
                .matches("u-[0-9a-f]{12}");
    }

    @Test
    void refNeverContainsTheEmailOrItsLocalPart() {
        String ref = SimulationUserRefMasker.of(userWithEmail(EMAIL));

        assertThat(ref).doesNotContain(EMAIL).doesNotContain("engineer");
    }

    @Test
    void differentUsersGetDifferentRefs() {
        assertThat(SimulationUserRefMasker.of(userWithEmail("a@sconnect-demo.invalid")))
                .isNotEqualTo(SimulationUserRefMasker.of(userWithEmail("b@sconnect-demo.invalid")));
    }

    @Test
    void missingEmailFallsBackToAStableIdBasedRef() {
        SecurityUser user = userWithEmail(null);

        assertThat(SimulationUserRefMasker.of(user))
                .matches("u-[0-9a-f]{12}")
                .isEqualTo(SimulationUserRefMasker.of(user));
    }

    @Test
    void nullUserYieldsTheNeutralRef() {
        assertThat(SimulationUserRefMasker.of(null)).matches("u-[0-9a-f]{12}");
    }
}
