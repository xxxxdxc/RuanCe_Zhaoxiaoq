// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.mail.javamail.JavaMailSender;
import com.sconnect.server.common.data.ApiFeature;
import com.sconnect.server.common.data.ApiUsageRecordState;
import com.sconnect.server.common.data.ApiUsageStateValue;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;

public interface MailService {

    void sendEmail(TenantId tenantId, String email, String subject, String message) throws SconnectException;

    void sendTestMail(TenantId tenantId, JsonNode config, String email) throws SconnectException;

    void sendActivationEmail(TenantId tenantId, String activationLink, long ttlMs, String email) throws SconnectException;

    void sendAccountActivatedEmail(TenantId tenantId, String loginLink, String email) throws SconnectException;

    void sendResetPasswordEmail(TenantId tenantId, String passwordResetLink, long ttlMs, String email) throws SconnectException;

    void sendResetPasswordEmailAsync(TenantId tenantId, String passwordResetLink, long ttlMs, String email);

    void sendPasswordWasResetEmail(TenantId tenantId, String loginLink, String email) throws SconnectException;

    void sendTwoFaVerificationEmail(TenantId tenantId, String email, String verificationCode, int expirationTimeSeconds) throws SconnectException;

    void send(TenantId tenantId, CustomerId customerId, ScEmail scEmail) throws SconnectException;

    void send(TenantId tenantId, CustomerId customerId, ScEmail scEmail, long timeout, JavaMailSender javaMailSender) throws SconnectException;

    void sendAccountLockoutEmail(TenantId tenantId, String lockoutEmail, String email, Integer maxFailedLoginAttempts) throws SconnectException;

    void sendApiFeatureStateEmail(TenantId tenantId, ApiFeature apiFeature, ApiUsageStateValue stateValue, String email, ApiUsageRecordState msg) throws SconnectException;

    void testConnection(TenantId tenantId) throws Exception;

    boolean isConfigured(TenantId tenantId);

}
