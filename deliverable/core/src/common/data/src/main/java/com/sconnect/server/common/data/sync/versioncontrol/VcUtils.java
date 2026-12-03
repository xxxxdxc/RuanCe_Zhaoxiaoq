// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.sync.versioncontrol;

import org.apache.commons.lang3.StringUtils;

public class VcUtils {

    private VcUtils() {}

    public static void checkBranchName(String branch) {
        if (StringUtils.isEmpty(branch)) return;

        boolean invalid = StringUtils.containsWhitespace(branch) ||
                StringUtils.containsAny(branch, "..", "~", "^", ":", "\\") ||
                StringUtils.endsWithAny(branch, "/", ".lock");
        if (invalid) {
            throw new IllegalArgumentException("Branch name is invalid");
        }
    }

}
