// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.sync.versioncontrol;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class EntityVersion implements Serializable {

    private static final long serialVersionUID = -3705022663019175258L;
    
    private long timestamp;
    private String id;
    private String name;
    private String author;
}
