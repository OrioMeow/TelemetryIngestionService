package com.smartvalve.domain.service;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;

public class MaxTemperatureRuleEvaluator implements AlertRuleEvaluator {

    @Override
    public AlertRule getRule() {
        return AlertRule.MAX_TEMPERATURE;
    }

    @Override
    public double getValue(TelemetryReading reading) {
        return reading.getTemperatureCelsius();
    }

    @Override
    public double getThreshold(DeviceProfile profile) {
        return profile.getMaxTemperatureCelsius();
    }

    @Override
    public boolean isViolated(TelemetryReading reading, DeviceProfile profile) {
        return reading.getTemperatureCelsius() > profile.getMaxTemperatureCelsius();
    }
}
