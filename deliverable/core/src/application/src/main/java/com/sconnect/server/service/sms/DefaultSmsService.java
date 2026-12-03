// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.sms;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedRuntimeException;
import org.springframework.stereotype.Service;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.rule.engine.api.SmsService;
import com.sconnect.rule.engine.api.sms.SmsSender;
import com.sconnect.rule.engine.api.sms.SmsSenderFactory;
import com.sconnect.server.common.data.AdminSettings;
import com.sconnect.server.common.data.ApiUsageRecordKey;
import com.sconnect.server.common.data.exception.SconnectErrorCode;
import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.sms.config.SmsProviderConfiguration;
import com.sconnect.server.common.data.sms.config.TestSmsRequest;
import com.sconnect.server.common.stats.ScApiUsageReportClient;
import com.sconnect.server.dao.exception.IncorrectParameterException;
import com.sconnect.server.dao.secret.SecretConfigurationService;
import com.sconnect.server.dao.settings.AdminSettingsService;
import com.sconnect.server.service.apiusage.ScApiUsageStateService;

@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultSmsService implements SmsService {

    private static final String SMS_SETTINGS_KEY = "sms";

    @Value("${actors.rule.allow_system_sms_service}")
    private boolean allowSystemSmsService;

    private final SmsSenderFactory smsSenderFactory;
    private final AdminSettingsService adminSettingsService;
    private final ScApiUsageStateService apiUsageStateService;
    private final ScApiUsageReportClient apiUsageClient;
    private final SecretConfigurationService secretConfigurationService;

    @Override
    public void sendSms(TenantId tenantId, CustomerId customerId, String[] numbersTo, String message) throws SconnectException {
        ConfigEntry configEntry = getConfig(tenantId, allowSystemSmsService);
        SmsProviderConfiguration configuration = JacksonUtil.convertValue(configEntry.jsonConfig, SmsProviderConfiguration.class);
        SmsSender smsSender = this.smsSenderFactory.createSmsSender(configuration);
        if (!configEntry.isSystem || apiUsageStateService.getApiUsageState(tenantId).isSmsSendEnabled()) {
            int smsCount = 0;
            try {
                for (String numberTo : numbersTo) {
                    smsCount += this.sendSms(smsSender, numberTo, message);
                }
            } finally {
                if (configEntry.isSystem && smsCount > 0) {
                    apiUsageClient.report(tenantId, customerId, ApiUsageRecordKey.SMS_EXEC_COUNT, smsCount);
                }
            }
        } else {
            throw new RuntimeException("SMS sending is disabled due to API limits!");
        }
    }

    @Override
    public void sendTestSms(TenantId tenantId, TestSmsRequest testSmsRequest) throws SconnectException {
        SmsSender testSmsSender;
        try {
            SmsProviderConfiguration configuration = secretConfigurationService.replaceSecretUsages(tenantId, testSmsRequest.getProviderConfiguration(), SmsProviderConfiguration.class);
            testSmsSender = this.smsSenderFactory.createSmsSender(configuration);
        } catch (Exception e) {
            throw handleException(e);
        }
        this.sendSms(testSmsSender, testSmsRequest.getNumberTo(), testSmsRequest.getMessage());
        testSmsSender.destroy();
    }

    @Override
    public boolean isConfigured(TenantId tenantId) {
        try {
            ConfigEntry configEntry = getConfig(tenantId, allowSystemSmsService);
            JacksonUtil.convertValue(configEntry.jsonConfig, SmsProviderConfiguration.class);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    protected int sendSms(SmsSender smsSender, String numberTo, String message) throws SconnectException {
        try {
            int sentSms = smsSender.sendSms(numberTo, message);
            log.trace("Successfully sent sms to number: {}", numberTo);
            return sentSms;
        } catch (Exception e) {
            throw handleException(e);
        }
    }

    private ConfigEntry getConfig(TenantId tenantId, boolean allowSystemSmsService) throws SconnectException {
        try {
            JsonNode jsonConfig = null;
            boolean isSystem = false;
            if (tenantId != null && !tenantId.isNullUid()) {
                AdminSettings adminSettings = adminSettingsService.findAdminSettingsByTenantIdAndKey(tenantId, SMS_SETTINGS_KEY);
                if (adminSettings != null) {
                    jsonConfig = adminSettings.getJsonValue();
                    JsonNode useSystemSmsSettingsNode = jsonConfig.get("useSystemSmsSettings");
                    if (useSystemSmsSettingsNode == null || useSystemSmsSettingsNode.asBoolean()) {
                        jsonConfig = null;
                    }
                }
            }
            if (jsonConfig == null) {
                if (!allowSystemSmsService) {
                    throw new RuntimeException("Access to System SMS Service is forbidden!");
                }
                AdminSettings settings = adminSettingsService.findAdminSettingsByKey(tenantId, SMS_SETTINGS_KEY);
                if (settings != null) {
                    jsonConfig = settings.getJsonValue();
                    isSystem = true;
                }
            }
            if (jsonConfig == null) {
                throw new IncorrectParameterException("Failed to get sms provider configuration. Settings not found!");
            }
            secretConfigurationService.replaceSecretUsages(isSystem ? TenantId.SYS_TENANT_ID : tenantId, jsonConfig);
            return new ConfigEntry(jsonConfig, isSystem);
        } catch (Exception e) {
            throw handleException(e);
        }
    }

    private static class ConfigEntry {

        JsonNode jsonConfig;
        boolean isSystem;

        ConfigEntry(JsonNode jsonConfig, boolean isSystem) {
            this.jsonConfig = jsonConfig;
            this.isSystem = isSystem;
        }

    }

    private SconnectException handleException(Exception exception) {
        String message;
        if (exception instanceof NestedRuntimeException) {
            message = ((NestedRuntimeException) exception).getMostSpecificCause().getMessage();
        } else {
            message = exception.getMessage();
        }
        log.warn("Unable to send SMS: {}", message);
        return new SconnectException(String.format("Unable to send SMS: %s", message),
                SconnectErrorCode.GENERAL);
    }

}
