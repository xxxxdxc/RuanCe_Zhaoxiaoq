// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.rule.engine.metadata;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.rule.engine.util.ContactBasedEntityDetails;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public abstract class ScAbstractGetEntityDetailsNodeConfiguration extends ScAbstractFetchToNodeConfiguration {

    private List<ContactBasedEntityDetails> detailsList;

}
