// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.entitiy.alarm;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.alarm.Alarm;
import com.sconnect.server.common.data.alarm.AlarmComment;
import com.sconnect.server.common.data.exception.SconnectException;

public interface ScAlarmCommentService {

    AlarmComment saveAlarmComment(Alarm alarm, AlarmComment alarmComment, User user) throws SconnectException;

    void deleteAlarmComment(Alarm alarm, AlarmComment alarmComment, User user) throws SconnectException;
}
