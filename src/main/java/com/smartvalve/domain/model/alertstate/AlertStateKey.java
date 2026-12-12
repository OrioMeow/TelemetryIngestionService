package com.smartvalve.domain.model.alertstate;

import com.smartvalve.domain.enums.AlertRule;

import java.util.Objects;

public class AlertStateKey {

    private String deviceId;
    private AlertRule rule;

    public AlertStateKey() {
    }

    public AlertStateKey(String deviceId, AlertRule rule) {
        this.deviceId = deviceId;
        this.rule = rule;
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

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        AlertStateKey that = (AlertStateKey) o;
        return Objects.equals(deviceId, that.deviceId) && rule == that.rule;
    }

    @Override
    public int hashCode() {
        return Objects.hash(deviceId, rule);
    }
}
