package com.smartvalve.domain.model.alertevent;

import com.smartvalve.domain.enums.AlertEventType;
import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertSeverity;

import java.time.Instant;

public class AlertClearedEvent implements AlertEvent {

    private String deviceId;
    private AlertRule rule;
    private AlertSeverity severity;
    private Instant clearedAt;

    public AlertClearedEvent() {
    }

    public AlertClearedEvent(String deviceId, AlertRule rule, AlertSeverity severity, Instant clearedAt) {
        this.deviceId = deviceId;
        this.rule = rule;
        this.severity = severity;
        this.clearedAt = clearedAt;
    }

    @Override
    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    @Override
    public AlertRule getRule() {
        return rule;
    }

    public void setRule(AlertRule rule) {
        this.rule = rule;
    }

    public AlertSeverity getSeverity() {
        return severity;
    }

    public void setSeverity(AlertSeverity severity) {
        this.severity = severity;
    }

    public Instant getClearedAt() {
        return clearedAt;
    }

    public void setClearedAt(Instant clearedAt) {
        this.clearedAt = clearedAt;
    }

    @Override
    public AlertEventType getEventType() {
        return AlertEventType.ALERT_CLEARED;
    }

    @Override
    public Instant getEventTime() {
        return clearedAt;
    }
}
