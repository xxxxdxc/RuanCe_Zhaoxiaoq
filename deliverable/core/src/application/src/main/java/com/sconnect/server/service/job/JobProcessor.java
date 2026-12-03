// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.job;

import com.sconnect.server.common.data.job.Job;
import com.sconnect.server.common.data.job.JobType;
import com.sconnect.server.common.data.job.task.Task;
import com.sconnect.server.common.data.job.task.TaskResult;

import java.util.List;
import java.util.function.Consumer;

public interface JobProcessor {

    int process(Job job, Consumer<Task<?>> taskConsumer) throws Exception;

    void reprocess(Job job, List<TaskResult> taskFailures, Consumer<Task<?>> taskConsumer) throws Exception;

    default void onJobFinished(Job job) {}

    JobType getType();

}
