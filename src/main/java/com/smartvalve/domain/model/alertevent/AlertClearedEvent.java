package com.smartvalve.domain.model.alertevent;

import com.smartvalve.domain.enums.AlertEventType;
import com.smartvalve.domain.enums.AlertRule;

import java.time.Instant;

public class AlertClearedEvent implements AlertEvent {

    private String deviceId;
    private AlertRule rule;
    private Instant clearedAt;

    public AlertClearedEvent() {
    }

    public AlertClearedEvent(String deviceId, AlertRule rule, Instant clearedAt) {
        this.deviceId = deviceId;
        this.rule = rule;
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
