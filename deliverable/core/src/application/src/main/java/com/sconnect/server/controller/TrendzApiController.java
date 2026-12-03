// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.controller;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.common.data.trendz.TrendzSummary;
import com.sconnect.server.common.data.trendz.TrendzUsage;
import com.sconnect.server.common.data.trendz.TrendzViewConfig;
import com.sconnect.server.common.data.trendz.TrendzViewConfigLite;
import com.sconnect.server.config.annotations.ApiOperation;
import com.sconnect.server.dao.trendz.TrendzApiService;
import com.sconnect.server.queue.util.ScCoreComponent;

import java.util.UUID;

import static com.sconnect.server.controller.ControllerConstants.PAGE_DATA_PARAMETERS;
import static com.sconnect.server.controller.ControllerConstants.PAGE_NUMBER_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.PAGE_SIZE_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.SORT_ORDER_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.SORT_PROPERTY_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.SYSTEM_OR_TENANT_AUTHORITY_PARAGRAPH;
import static com.sconnect.server.controller.ControllerConstants.TENANT_OR_CUSTOMER_AUTHORITY_PARAGRAPH;
import static com.sconnect.server.controller.ControllerConstants.TRENDZ_ENDPOINT_AVAILABILITY_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.TRENDZ_VIEW_ID_PARAM_DESCRIPTION;
import static com.sconnect.server.controller.ControllerConstants.TRENDZ_VIEW_TEXT_SEARCH_DESCRIPTION;

@RestController
@ScCoreComponent
@RequiredArgsConstructor
@RequestMapping("/api/trendz")
public class TrendzApiController extends BaseController {

    private static final String TRENDZ_VIEW_ID = "viewId";

    private final TrendzApiService trendzApiService;

    @ApiOperation(value = "Get Trendz Views (getTrendzViews)",
            notes = "Returns a page of Trendz views that are available for the current user. " +
                    TRENDZ_ENDPOINT_AVAILABILITY_DESCRIPTION + PAGE_DATA_PARAMETERS + TENANT_OR_CUSTOMER_AUTHORITY_PARAGRAPH)
    @GetMapping(path = "/view/all", params = {"pageSize", "page"})
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    public PageData<TrendzViewConfigLite> getTrendzViews(
            @Parameter(description = PAGE_SIZE_DESCRIPTION, required = true)
            @RequestParam int pageSize,
            @Parameter(description = PAGE_NUMBER_DESCRIPTION, required = true)
            @RequestParam int page,
            @Parameter(description = TRENDZ_VIEW_TEXT_SEARCH_DESCRIPTION)
            @RequestParam(required = false) String textSearch,
            @Parameter(description = SORT_PROPERTY_DESCRIPTION, schema = @Schema(allowableValues = {"name", "createdAt", "updatedAt", "favorite"}))
            @RequestParam(required = false) String sortProperty,
            @Parameter(description = SORT_ORDER_DESCRIPTION, schema = @Schema(allowableValues = {"ASC", "DESC"}))
            @RequestParam(required = false) String sortOrder
    ) throws SconnectException {
        PageLink pageLink = createPageLink(pageSize, page, textSearch, sortProperty, sortOrder);
        User user = getCurrentUser();
        return trendzApiService.getAllViews(user, pageLink);
    }

    @ApiOperation(value = "Get Trendz View by Id (getTrendzViewById)",
            notes = "Fetch the Trendz View object based on the provided Trendz View Id. " +
                    TRENDZ_ENDPOINT_AVAILABILITY_DESCRIPTION + TENANT_OR_CUSTOMER_AUTHORITY_PARAGRAPH)
    @GetMapping("/view/{viewId}")
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    public TrendzViewConfig getTrendzViewById(
            @Parameter(description = TRENDZ_VIEW_ID_PARAM_DESCRIPTION)
            @PathVariable(TRENDZ_VIEW_ID) String strViewId
    ) throws SconnectException {
        checkParameter(TRENDZ_VIEW_ID, strViewId);
        UUID viewId = toUUID(strViewId);
        User user = getCurrentUser();
        return trendzApiService.getViewById(user, viewId);
    }

    @ApiOperation(value = "Get Trendz Summary (getTrendzSummary)",
            notes = "Fetch the Trendz summary object. " +
                    TRENDZ_ENDPOINT_AVAILABILITY_DESCRIPTION + TENANT_OR_CUSTOMER_AUTHORITY_PARAGRAPH)
    @GetMapping("/summary")
    @PreAuthorize("hasAnyAuthority('TENANT_ADMIN', 'CUSTOMER_USER')")
    public TrendzSummary getTrendzSummary() throws SconnectException {
        User user = getCurrentUser();
        return trendzApiService.getTrendzSummary(user);
    }

    @ApiOperation(value = "Get Trendz Usage (getTrendzUsage)",
            notes = "Fetch the Trendz usage object. " +
                    TRENDZ_ENDPOINT_AVAILABILITY_DESCRIPTION + SYSTEM_OR_TENANT_AUTHORITY_PARAGRAPH)
    @GetMapping("/usage")
    @PreAuthorize("hasAnyAuthority('SYS_ADMIN', 'TENANT_ADMIN')")
    public TrendzUsage getTrendzUsage() throws SconnectException {
        User user = getCurrentUser();
        return trendzApiService.getTrendzUsage(user);
    }
}
