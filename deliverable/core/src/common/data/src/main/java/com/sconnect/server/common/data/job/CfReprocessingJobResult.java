// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.job;

public class CfReprocessingJobResult extends JobResult {

    @Override
    public JobType getJobType() {
        return JobType.CF_REPROCESSING;
    }

}
