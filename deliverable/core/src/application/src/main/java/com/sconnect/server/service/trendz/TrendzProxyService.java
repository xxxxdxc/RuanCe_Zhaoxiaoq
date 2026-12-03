// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.trendz;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import com.sconnect.server.common.data.exception.SconnectException;

public interface TrendzProxyService {
    ResponseEntity<byte[]> proxy(HttpServletRequest request, byte[] body) throws SconnectException;
}
