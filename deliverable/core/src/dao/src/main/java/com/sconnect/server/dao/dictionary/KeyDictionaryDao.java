// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.dictionary;


import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.PageLink;
import com.sconnect.server.dao.model.sqlts.dictionary.KeyDictionaryEntry;

public interface KeyDictionaryDao {

    Integer getOrSaveKeyId(String strKey);

    String getKey(Integer keyId);

    PageData<KeyDictionaryEntry> findAll(PageLink pageLink);
}
