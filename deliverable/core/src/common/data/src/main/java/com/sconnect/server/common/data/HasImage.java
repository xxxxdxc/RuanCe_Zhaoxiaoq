// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data;

public interface HasImage extends HasTenantId, HasName {

    String getImage();

    void setImage(String image);

}
