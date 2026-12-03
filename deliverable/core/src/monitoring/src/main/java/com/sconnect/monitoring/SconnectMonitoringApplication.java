// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.monitoring;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.scheduling.annotation.EnableScheduling;
import com.sconnect.common.util.SconnectExecutors;
import com.sconnect.monitoring.data.notification.InfoNotification;
import com.sconnect.monitoring.notification.NotificationService;
import com.sconnect.monitoring.service.BaseMonitoringService;
import com.sconnect.monitoring.service.MonitoringEntityService;
import jakarta.annotation.PreDestroy;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@SpringBootApplication
@EnableScheduling
@Slf4j
@RequiredArgsConstructor
public class SconnectMonitoringApplication {

    private final List<BaseMonitoringService<?, ?>> monitoringServices;
    private final MonitoringEntityService entityService;
    private final NotificationService notificationService;

    @Value("${monitoring.monitoring_rate_ms}")
    private int monitoringRateMs;

    ScheduledExecutorService scheduler = SconnectExecutors.newSingleThreadScheduledExecutor("monitoring");

    public static void main(String[] args) {
        new SpringApplicationBuilder(SconnectMonitoringApplication.class)
                .properties(Map.of("spring.config.name", "sc-monitoring"))
                .run(args);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startMonitoring() {
        entityService.checkEntities();
        monitoringServices.forEach(BaseMonitoringService::init);

        for (int i = 0; i < monitoringServices.size(); i++) {
            int initialDelay = (monitoringRateMs / monitoringServices.size()) * i;
            BaseMonitoringService<?, ?> service = monitoringServices.get(i);
            log.info("Scheduling initialDelay {}, fixedDelay {} for monitoring '{}' ", initialDelay, monitoringRateMs, service.getClass().getSimpleName());
            scheduler.scheduleWithFixedDelay(service::runChecks, initialDelay, monitoringRateMs, TimeUnit.MILLISECONDS);
        }

        String publicDashboardUrl = entityService.getDashboardPublicLink();
        notificationService.sendNotification(new InfoNotification(":rocket: <"+publicDashboardUrl+"|Monitoring> started"));
    }

    @EventListener(ContextClosedEvent.class)
    public void onShutdown(ContextClosedEvent event) {
        log.info("Shutting down monitoring service");
        try {
            var futures = notificationService.sendNotification(new InfoNotification(":warning: Monitoring is shutting down"));
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            log.warn("Failed to send shutdown notification", e);
        }
    }

    @PreDestroy
    public void shutdownScheduler() {
        scheduler.shutdown();
    }

}
