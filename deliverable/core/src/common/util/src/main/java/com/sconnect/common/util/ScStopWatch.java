// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.common.util;

import org.springframework.util.StopWatch;

/**
 * Utility method that extends Spring Framework StopWatch
 * It is a MONOTONIC time stopwatch.
 * It is a replacement for any measurements with a wall-clock like System.currentTimeMillis()
 * It is not affected by leap second, day-light saving and wall-clock adjustments by manual or network time synchronization
 * The main features is a single call for common use cases:
 *  - create and start: ScStopWatch sw = ScStopWatch.startNew()
 *  - stop and get: sw.stopAndGetTotalTimeMillis() or sw.stopAndGetLastTaskTimeMillis()
 * */
public class ScStopWatch extends StopWatch {

    public static ScStopWatch create(){
        return create("");
    }

    public static ScStopWatch create(String taskName){
        ScStopWatch stopWatch = new ScStopWatch();
        stopWatch.start(taskName);
        return stopWatch;
    }

    public void startNew(String taskName){
        stop();
        start(taskName);
    }

    public long stopAndGetTotalTimeMillis(){
        stop();
        return getTotalTimeMillis();
    }

    public long stopAndGetTotalTimeNanos(){
        stop();
        return lastTaskInfo().getTimeNanos();
    }

    public long stopAndGetLastTaskTimeMillis(){
        stop();
        return lastTaskInfo().getTimeMillis();
    }

    public long stopAndGetLastTaskTimeNanos(){
        stop();
        return lastTaskInfo().getTimeNanos();
    }

    public void stopAndStart(String task){
        stop();
        start(task);
    }

}
