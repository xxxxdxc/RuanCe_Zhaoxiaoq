// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.cf;

import com.sconnect.server.common.data.job.task.CfReprocessingTask;

public interface CalculatedFieldReprocessingService {

    void reprocess(CfReprocessingTask task) throws Exception;

}
