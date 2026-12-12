package com.smartvalve.domain.model.alertevent;

import com.smartvalve.domain.enums.AlertEventType;
import com.smartvalve.domain.enums.AlertRule;

import java.time.Instant;

public class AlertRaisedEvent implements AlertEvent {

    private String deviceId;
    private AlertRule rule;
    private double value;
    private double threshold;
    private Instant raisedAt;

    public AlertRaisedEvent() {
    }

    public AlertRaisedEvent(String deviceId, AlertRule rule, double value, double threshold, Instant raisedAt) {
        this.deviceId = deviceId;
        this.rule = rule;
        this.value = value;
        this.threshold = threshold;
        this.raisedAt = raisedAt;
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

    public double getValue() {
        return value;
    }

    public void setValue(double value) {
        this.value = value;
    }

    public double getThreshold() {
        return threshold;
    }

    public void setThreshold(double threshold) {
        this.threshold = threshold;
    }

    public Instant getRaisedAt() {
        return raisedAt;
    }

    public void setRaisedAt(Instant raisedAt) {
        this.raisedAt = raisedAt;
    }

    @Override
    public AlertEventType getEventType() {
        return AlertEventType.ALERT_RAISED;
    }

    @Override
    public Instant getEventTime() {
        return raisedAt;
    }
}
