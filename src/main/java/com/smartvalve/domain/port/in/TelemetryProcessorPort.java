package com.smartvalve.domain.port.in;

import com.smartvalve.domain.model.telemetry.TelemetryReading;

import java.util.Collections;
import java.util.List;

public interface TelemetryProcessorPort {

    void processBatch(List<TelemetryReading> readings);

    default void process(TelemetryReading reading) {
        processBatch(Collections.singletonList(reading));
    }
}
