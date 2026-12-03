// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.trendz;

import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.trendz.TrendzSummary;
import com.sconnect.server.common.data.trendz.TrendzUsage;
import com.sconnect.server.common.data.trendz.TrendzViewConfig;
import com.sconnect.server.common.data.trendz.TrendzViewConfigLite;

import java.util.UUID;

public interface TrendzApiService {
    TrendzViewConfig getViewById(User user, UUID viewId) throws SconnectException;

    PageData<TrendzViewConfigLite> getAllViews(User user, PageLink pageLink) throws SconnectException;

    TrendzSummary getTrendzSummary(User user) throws SconnectException;

    TrendzUsage getTrendzUsage(User user) throws SconnectException;
}
