// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
/**
 * The {@code pe} segment of this package name is load-bearing: the fully-qualified class name of a rule node is
 * persisted as {@code rule_node.type}, so renaming the package would orphan every existing Twilio rule node
 * without a data migration.
 */
package com.sconnect.rule.engine.pe.twilio;
