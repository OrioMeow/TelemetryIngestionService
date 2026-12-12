package com.smartvalve.domain.model.alertstate;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.AlertSeverity;
import com.smartvalve.domain.enums.AlertStatus;

import java.time.Instant;

public class AlertState {

    private String deviceId;
    private AlertRule rule;
    private AlertStatus status;
    private Double lastValue;
    private Double threshold;
    private AlertSeverity lastSeverity;
    private Long lastSequenceNumber;
    private Instant lastTelemetryTimestamp;
    private Instant updatedAt;

    public AlertState() {
    }

    public AlertState(String deviceId, AlertRule rule, AlertStatus status, Double lastValue, Double threshold,
                      AlertSeverity lastSeverity, Long lastSequenceNumber,
                      Instant lastTelemetryTimestamp, Instant updatedAt) {
        this.deviceId = deviceId;
        this.rule = rule;
        this.status = status;
        this.lastValue = lastValue;
        this.threshold = threshold;
        this.lastSeverity = lastSeverity;
        this.lastSequenceNumber = lastSequenceNumber;
        this.lastTelemetryTimestamp = lastTelemetryTimestamp;
        this.updatedAt = updatedAt;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public AlertRule getRule() {
        return rule;
    }

    public void setRule(AlertRule rule) {
        this.rule = rule;
    }

    public AlertStatus getStatus() {
        return status;
    }

    public void setStatus(AlertStatus status) {
        this.status = status;
    }

    public Double getLastValue() {
        return lastValue;
    }

    public void setLastValue(Double lastValue) {
        this.lastValue = lastValue;
    }

    public Double getThreshold() {
        return threshold;
    }

    public void setThreshold(Double threshold) {
        this.threshold = threshold;
    }

    public AlertSeverity getLastSeverity() {
        return lastSeverity;
    }

    public void setLastSeverity(AlertSeverity lastSeverity) {
        this.lastSeverity = lastSeverity;
    }

    public Long getLastSequenceNumber() {
        return lastSequenceNumber;
    }

    public void setLastSequenceNumber(Long lastSequenceNumber) {
        this.lastSequenceNumber = lastSequenceNumber;
    }

    public Instant getLastTelemetryTimestamp() {
        return lastTelemetryTimestamp;
    }

    public void setLastTelemetryTimestamp(Instant lastTelemetryTimestamp) {
        this.lastTelemetryTimestamp = lastTelemetryTimestamp;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public AlertStateKey key() {
        return new AlertStateKey(deviceId, rule);
    }
}
