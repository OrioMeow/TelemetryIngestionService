package com.smartvalve.domain.service;

import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;

public interface AlertRuleEvaluator {

    AlertRule getRule();

    double getValue(TelemetryReading reading);

    double getThreshold(DeviceProfile profile);

    boolean isViolated(TelemetryReading reading, DeviceProfile profile);
}
