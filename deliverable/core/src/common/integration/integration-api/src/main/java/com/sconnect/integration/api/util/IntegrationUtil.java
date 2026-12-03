// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.sconnect.integration.api.SconnectPlatformIntegration;
import com.sconnect.server.common.data.integration.IntegrationType;

public class IntegrationUtil {

    public static SconnectPlatformIntegration<?> createPlatformIntegration(IntegrationType type, JsonNode configuration, boolean remote, Object param) throws Exception {
        switch (type) {
            case HTTP:
                return newInstance("com.sconnect.integration.http.basic.BasicHttpIntegration");
            case LORIOT:
                return newInstance("com.sconnect.integration.http.loriot.LoriotIntegration");
            case SIGFOX:
                return newInstance("com.sconnect.integration.http.sigfox.SigFoxIntegration");
            case OCEANCONNECT:
                return newInstance("com.sconnect.integration.http.oc.OceanConnectIntegration");
            case THINGPARK:
                return newInstance("com.sconnect.integration.http.thingpark.ThingParkIntegration");
            case TPE:
                return newInstance("com.sconnect.integration.http.thingpark.ThingParkIntegrationEnterprise");
            case TMOBILE_IOT_CDP:
                return newInstance("com.sconnect.integration.http.tmobile.TMobileIotCdpIntegration");
            case CHIRPSTACK:
                return newInstance("com.sconnect.integration.http.chirpstack.ChirpStackIntegration");
            case PARTICLE:
                return newInstance("com.sconnect.integration.http.particle.ParticleIntegration");
            case KPN:
                return newInstance("com.sconnect.integration.http.kpn.KpnIntegration");
            case MQTT:
                return newInstance("com.sconnect.integration.mqtt.basic.BasicMqttIntegration");
            case AWS_IOT:
                return newInstance("com.sconnect.integration.mqtt.aws.AwsIotIntegration");
            case PUB_SUB:
                return newInstance("com.sconnect.gcloud.pubsub.PubSubIntegration");
            case TTI:
            case TTN:
                return newInstance("com.sconnect.integration.mqtt.ttn.TtnIntegration");
            case AZURE_EVENT_HUB:
                return newInstance("com.sconnect.integration.azure.AzureEventHubIntegration");
            case AZURE_IOT_HUB:
                return newInstance("com.sconnect.integration.mqtt.azure.AzureIotHubIntegration");
            case OPC_UA:
                return newInstance("com.sconnect.integration.opcua.OpcUaIntegration");
            case AWS_SQS:
                return newInstance("com.sconnect.integration.aws.sqs.AwsSqsIntegration");
            case AWS_KINESIS:
                return newInstance("com.sconnect.integration.aws.kinesis.AwsKinesisIntegration");
            case KAFKA:
                return newInstance("com.sconnect.integration.kafka.basic.BasicKafkaIntegration");
            case RABBITMQ:
                return newInstance("com.sconnect.integration.rabbitmq.RabbitMQIntegration");
            case APACHE_PULSAR:
                return newInstance("com.sconnect.integration.apache.pulsar.basic.BasicPulsarIntegration");
            case TUYA:
                return newInstance("com.sconnect.integration.tuya.TuyaIntegration");
            case COAP:
                return newInstance("com.sconnect.integration.coap.CoapIntegration", param);
            case TCP:
                if (remote) {
                    return newInstance("com.sconnect.integration.tcpip.tcp.BasicTcpIntegration");
                } else {
                    throw new RuntimeException("TCP Integration should be executed remotely!");
                }
            case UDP:
                if (remote) {
                    return newInstance("com.sconnect.integration.tcpip.udp.BasicUdpIntegration");
                } else {
                    throw new RuntimeException("TCP Integration should be executed remotely!");
                }
            case CUSTOM:
                if (remote) {
                    return newInstance(configuration.get("clazz").asText());
                } else {
                    throw new RuntimeException("Custom Integrations should be executed remotely!");
                }
            case AZURE_SERVICE_BUS:
                return newInstance("com.sconnect.integration.azure.AzureServiceBusIntegration");
            default:
                throw new RuntimeException("Not Implemented!");
        }
    }

    private static SconnectPlatformIntegration<?> newInstance(String clazz) throws Exception {
        return newInstance(clazz, null);
    }

    private static SconnectPlatformIntegration<?> newInstance(String clazz, Object param) throws Exception {
        if (param != null) {
            return (SconnectPlatformIntegration<?>) Class.forName(clazz).getDeclaredConstructors()[0].newInstance(param);
        } else {
            return (SconnectPlatformIntegration<?>) Class.forName(clazz).getDeclaredConstructor().newInstance();
        }
    }

}
