// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.scheduler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scheduling a report is one JSON document: type, schedule and configuration. The
 * scheduler reads it through {@link SchedulerEventInfo#toDescriptor()}, and the report
 * job branch is chosen by {@link SchedulerEvent#isReportProducing}. Both are pure
 * functions of that JSON, so they can be pinned here without a scheduler, a database or
 * a running server.
 */
class SchedulerScheduleTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static JsonNode json(String value) {
        try {
            return MAPPER.readTree(value);
        } catch (Exception e) {
            throw new IllegalArgumentException(value, e);
        }
    }

    private static final String TIMEZONE = "Europe/Kyiv";

    private static SchedulerEventInfo event(String scheduleJson) {
        SchedulerEventInfo info = new SchedulerEventInfo();
        info.setName("Weekly devices report");
        info.setType("generateReport");
        info.setEnabled(true);
        info.setSchedule(json(scheduleJson));
        return info;
    }

    @Test
    void descriptorReadsStartTimeTimezoneAndRepeat() {
        long start = 1_800_000_000_000L;
        SchedulerEventInfo info = event("""
                {"startTime": %d, "timezone": "%s",
                 "repeat": {"type": "TIMER", "repeatInterval": 2, "timeUnit": "HOURS", "endsOn": %d}}
                """.formatted(start, TIMEZONE, start + 86_400_000L));

        SchedulerEventDescriptor descriptor = info.toDescriptor();

        assertThat(descriptor.startTime()).isEqualTo(start);
        assertThat(descriptor.timezone()).isEqualTo(TIMEZONE);
        assertThat(descriptor.repeat()).isInstanceOf(TimerRepeat.class);
        assertThat(((TimerRepeat) descriptor.repeat()).getRepeatInterval()).isEqualTo(2);
    }

    @Test
    void aOneShotScheduleFiresOnceAtItsStartTimeAndNeverAgain() {
        long start = 1_800_000_000_000L;
        SchedulerEventDescriptor descriptor = event("""
                {"startTime": %d, "timezone": "%s"}
                """.formatted(start, TIMEZONE)).toDescriptor();

        assertThat(descriptor.getNextEventTime(start - 1_000L)).isEqualTo(start);
        assertThat(descriptor.getNextEventTime(start)).isZero();
        assertThat(descriptor.passedAway(start + 1)).isTrue();
    }

    @Test
    void aTimerRepeatProducesTheNextSlotAndStopsAtItsEnd() {
        long start = 1_800_000_000_000L;
        long endsOn = start + 3 * 60_000L;
        SchedulerEventDescriptor descriptor = event("""
                {"startTime": %d, "timezone": "%s",
                 "repeat": {"type": "TIMER", "repeatInterval": 1, "timeUnit": "MINUTES", "endsOn": %d}}
                """.formatted(start, TIMEZONE, endsOn)).toDescriptor();

        assertThat(descriptor.getNextEventTime(start - 1)).isEqualTo(start);
        assertThat(descriptor.getNextEventTime(start)).isEqualTo(start + 60_000L);
        assertThat(descriptor.getNextEventTime(start + 60_000L)).isEqualTo(start + 120_000L);
        // The last slot is the one before endsOn; afterwards the descriptor is spent.
        assertThat(descriptor.getNextEventTime(endsOn)).isZero();
        assertThat(descriptor.passedAway(endsOn + 1)).isTrue();
    }

    /**
     * The scheduler dispatches a report job on the event type alone, so both report types
     * count as report producing, including the rule-node alias that arrives through
     * {@code msgType}. Every other type goes to the rule engine.
     */
    @Test
    void reportProducingRecognisesBothReportTypes() {
        String plain = "{}";
        assertThat(SchedulerEvent.isReportProducing("generateReport", json(plain))).isTrue();
        assertThat(SchedulerEvent.isReportProducing("generateDashboardReport", json(plain)))
                .isTrue();
        assertThat(SchedulerEvent.isReportProducing("POST_TELEMETRY_REQUEST", json(plain)))
                .isFalse();
        // The resolved message type is honoured as well, because the dashboard report is
        // reached through it.
        assertThat(SchedulerEvent.isReportProducing("CUSTOM",
                json("{\"msgType\": \"generateReport\"}"))).isTrue();
    }

    @Test
    void resolveMsgTypePrefersTheConfiguration() {
        assertThat(SchedulerEvent.resolveMsgType("generateReport", json("{}")))
                .isEqualTo("generateReport");
        assertThat(SchedulerEvent.resolveMsgType("generateReport",
                json("{\"msgType\": \"POST_TELEMETRY_REQUEST\"}")))
                .isEqualTo("POST_TELEMETRY_REQUEST");
    }

    /**
     * A report event carries the template and the user to render as. The schedule and the
     * configuration are separate JSON documents, and a schedule without the report config
     * is what the scheduler rejects when it fires.
     */
    @Test
    void reportConfigurationDeserialisesFromTheEventBody() {
        String configuration = """
                {"reportTemplateId": {"entityType": "REPORT_TEMPLATE", "id": "9b2b1a10-0000-0000-0000-000000000001"},
                 "userId": {"entityType": "USER", "id": "9b2b1a10-0000-0000-0000-000000000002"},
                 "timezone": "Europe/Kyiv",
                 "makePublic": false}
                """;
        var config = MAPPER.convertValue(json(configuration),
                com.sconnect.server.common.data.report.ReportConfig.class);

        assertThat(config.getReportTemplateId().getId().toString())
                .isEqualTo("9b2b1a10-0000-0000-0000-000000000001");
        assertThat(config.getUserId().getId().toString())
                .isEqualTo("9b2b1a10-0000-0000-0000-000000000002");
        assertThat(config.getTimezone()).isEqualTo(TIMEZONE);
        assertThat(config.isMakePublic()).isFalse();
    }

    /**
     * The descriptor is what the scheduler caches per event, and an event it cannot read is
     * skipped. A schedule with no timezone is therefore a silent no-op, not a crash.
     */
    @Test
    void aScheduleWithoutTimezoneStillDescribesItsStartTime() {
        long start = 1_800_000_000_000L;
        SchedulerEventDescriptor descriptor = event("""
                {"startTime": %d}
                """.formatted(start)).toDescriptor();

        assertThat(descriptor.startTime()).isEqualTo(start);
        assertThat(descriptor.getNextEventTime(start - 1)).isEqualTo(start);
    }

}
