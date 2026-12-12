package com.smartvalve.domain.service;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;

public class MinBatteryRuleEvaluator implements AlertRuleEvaluator {

    @Override
    public AlertRule getRule() {
        return AlertRule.MIN_BATTERY;
    }

    @Override
    public double getValue(TelemetryReading reading) {
        return reading.getBatteryPercent();
    }

    @Override
    public double getThreshold(DeviceProfile profile) {
        return profile.getMinBatteryPercent();
    }

    @Override
    public boolean isViolated(TelemetryReading reading, DeviceProfile profile) {
        return reading.getBatteryPercent() < profile.getMinBatteryPercent();
    }
}
