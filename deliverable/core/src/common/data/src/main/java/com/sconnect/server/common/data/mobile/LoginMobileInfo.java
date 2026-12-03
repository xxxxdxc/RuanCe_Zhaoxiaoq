// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.data.mobile;

import com.sconnect.server.common.data.mobile.app.MobileAppVersionInfo;
import com.sconnect.server.common.data.mobile.app.StoreInfo;
import com.sconnect.server.common.data.oauth2.OAuth2ClientLoginInfo;
import com.sconnect.server.common.data.selfregistration.SignUpSelfRegistrationParams;

import java.util.List;

public record LoginMobileInfo(List<OAuth2ClientLoginInfo> oAuth2ClientLoginInfos,
                              SignUpSelfRegistrationParams selfRegistrationParams,
                              StoreInfo storeInfo,
                              MobileAppVersionInfo versionInfo) {
}
