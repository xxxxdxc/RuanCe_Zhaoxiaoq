// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.monitoring.data.cmd;

import lombok.Data;

import java.util.List;

@Data
public class CmdsWrapper {

    private List<EntityDataCmd> entityDataCmds;

}
