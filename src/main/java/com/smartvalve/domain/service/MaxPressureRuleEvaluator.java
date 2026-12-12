package com.smartvalve.domain.service;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;

public class MaxPressureRuleEvaluator implements AlertRuleEvaluator {

    @Override
    public AlertRule getRule() {
        return AlertRule.MAX_PRESSURE;
    }

    @Override
    public double getValue(TelemetryReading reading) {
        return reading.getPressureBar();
    }

    @Override
    public double getThreshold(DeviceProfile profile) {
        return profile.getMaxPressureBar();
    }

    @Override
    public boolean isViolated(TelemetryReading reading, DeviceProfile profile) {
        return reading.getPressureBar() > profile.getMaxPressureBar();
    }
}
