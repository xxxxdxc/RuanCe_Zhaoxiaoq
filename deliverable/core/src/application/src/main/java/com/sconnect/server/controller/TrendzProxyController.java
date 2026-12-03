// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.config.annotations.ApiOperation;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.trendz.TrendzProxyService;

import static com.sconnect.server.controller.ControllerConstants.AVAILABLE_FOR_ANY_AUTHORIZED_USER;
import static com.sconnect.server.controller.ControllerConstants.TRENDZ_ENDPOINT_AVAILABILITY_DESCRIPTION;

@RestController
@ScCoreComponent
@RequiredArgsConstructor
@RequestMapping
public class TrendzProxyController extends BaseController {
    private final TrendzProxyService trendzProxyService;

    @ApiOperation(value = "Forward Authorized Requests to Trendz",
            notes = "Forwards authorized requests (/apiTrendz/**) to Trendz using the Trendz internal URL. " +
                    TRENDZ_ENDPOINT_AVAILABILITY_DESCRIPTION + AVAILABLE_FOR_ANY_AUTHORIZED_USER)
    @RequestMapping("/apiTrendz/**")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN', 'CUSTOMER_USER')")
    public ResponseEntity<byte[]> handleAuthorizedTrendzRequests(HttpServletRequest request, @RequestBody(required = false) byte[] body) throws SconnectException {
        return trendzProxyService.proxy(request, body);
    }

    @ApiOperation(value = "Forward Unauthorized Requests to Trendz",
            notes = "Forwards unauthorized requests (/apiTrendz/publicApi/**, /trendz/**) to Trendz using the Trendz internal URL. " +
                    TRENDZ_ENDPOINT_AVAILABILITY_DESCRIPTION + AVAILABLE_FOR_ANY_AUTHORIZED_USER)
    @RequestMapping({"/apiTrendz/publicApi/**", "/trendz/**"})
    public ResponseEntity<byte[]> handleUnauthorizedTrendzRequests(HttpServletRequest request, @RequestBody(required = false) byte[] body) throws SconnectException {
        return trendzProxyService.proxy(request, body);
    }
}
