// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.trendz;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.trendz.TrendzSummary;
import com.sconnect.server.common.data.trendz.TrendzUsage;
import com.sconnect.server.common.data.trendz.TrendzViewConfig;
import com.sconnect.server.common.data.trendz.TrendzViewConfigLite;
import com.sconnect.server.dao.trendz.TrendzApiService;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultTrendzApiService implements TrendzApiService {
    private final TrendzClient trendzClient;

    @Override
    public TrendzViewConfig getViewById(User user, UUID viewId) throws SconnectException {
        return trendzClient.getTrendzViewById(viewId, user);
    }

    @Override
    public PageData<TrendzViewConfigLite> getAllViews(User user, PageLink pageLink) throws SconnectException {
        return trendzClient.getAllTrendzViews(pageLink, user)
                .toPageData();
    }

    @Override
    public TrendzSummary getTrendzSummary(User user) throws SconnectException {
        return trendzClient.getTrendzSummary(user);
    }

    @Override
    public TrendzUsage getTrendzUsage(User user) throws SconnectException {
        return trendzClient.getTrendzUsage(user);
    }
}
