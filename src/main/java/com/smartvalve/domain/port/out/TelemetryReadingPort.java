package com.smartvalve.domain.port.out;

import com.smartvalve.domain.enums.SaveTelemetryResult;
import com.smartvalve.domain.model.telemetry.TelemetryIdentity;
import com.smartvalve.domain.model.telemetry.TelemetryReading;

import java.util.List;
import java.util.Map;

public interface TelemetryReadingPort {

    Map<TelemetryIdentity, SaveTelemetryResult> saveAllIfNotExists(List<TelemetryReading> readings);

    List<TelemetryReading> findLatestByDeviceIdAndSequenceNumber(String deviceId, long sequenceNumber, int limit);
}
