package com.smartvalve.config.observability;

import com.smartvalve.domain.model.alertevent.AlertEvent;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SmartValveMetrics {

    private static final String TELEMETRY_INVALID = "smartvalve.telemetry.invalid";
    private static final String ALERTS_PUBLISHED = "smartvalve.alerts.published";
    private static final String REASON_TAG = "reason";
    private static final String EVENT_TYPE_TAG = "eventType";

    private final MeterRegistry meterRegistry;

    public SmartValveMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void countInvalidTelemetry(String reason) {
        meterRegistry.counter(TELEMETRY_INVALID, REASON_TAG, reason).increment();
    }

    public void countPublishedAlert(List<AlertEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        for (AlertEvent event : events) {
            meterRegistry.counter(ALERTS_PUBLISHED, EVENT_TYPE_TAG, event.getEventType().name()).increment();
        }
    }
}
