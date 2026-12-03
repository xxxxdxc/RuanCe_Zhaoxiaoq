// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql.cf;

import org.springframework.data.domain.Pageable;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.page.PageData;

public interface NativeCalculatedFieldRepository {

    PageData<CalculatedField> findCalculatedFields(Pageable pageable);

}
