package com.smartvalve.application.service;

import com.smartvalve.domain.model.telemetry.TelemetryIdentity;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import com.smartvalve.domain.port.out.TelemetryReadingPort;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class TelemetrySmoothingService {

    @Resource
    private TelemetryReadingPort telemetryReadingPort;
    @Value("${smart-valve.alert.rolling-window-size:5}")
    private int rollingWindowSize = 5;

    public List<TelemetryReading> smooth(List<TelemetryReading> readings) {
        if (rollingWindowSize <= 0 || CollectionUtils.isEmpty(readings)) {
            return readings;
        }

        Map<TelemetryIdentity, TelemetryReading> smoothedByIdentity = new LinkedHashMap<>();
        Map<String, List<TelemetryReading>> readingsByDevice = readings.stream()
                .collect(Collectors.groupingBy(TelemetryReading::getDeviceId));

        for (Map.Entry<String, List<TelemetryReading>> entry : readingsByDevice.entrySet()) {
            List<TelemetryReading> oneDeviceReadings = entry.getValue().stream()
                    .sorted(Comparator.comparingLong(TelemetryReading::getSequenceNumber)
                            .thenComparing(TelemetryReading::getTimestamp))
                    .toList();
            long maxSequenceNumber = oneDeviceReadings.get(oneDeviceReadings.size() - 1).getSequenceNumber();
            int queryLimit = rollingWindowSize + oneDeviceReadings.size() - 1;
            List<TelemetryReading> latestReadings = CollectionUtils.emptyIfNull(
                            telemetryReadingPort.findLatestByDeviceIdAndSequenceNumber(
                                    entry.getKey(), maxSequenceNumber, queryLimit))
                    .stream()
                    .sorted(Comparator.comparingLong(TelemetryReading::getSequenceNumber))
                    .toList();

            for (TelemetryReading reading : oneDeviceReadings) {
                smoothedByIdentity.put(reading.identity(), smoothReading(reading, latestReadings));
            }
        }
        return readings.stream()
                .map(reading -> smoothedByIdentity.get(reading.identity()))
                .toList();
    }

    private TelemetryReading smoothReading(TelemetryReading reading, List<TelemetryReading> latestReadings) {
        List<TelemetryReading> windowReadings = CollectionUtils.emptyIfNull(latestReadings).stream()
                .filter(candidate -> candidate.getSequenceNumber() <= reading.getSequenceNumber())
                .sorted(Comparator.comparingLong(TelemetryReading::getSequenceNumber).reversed())
                .limit(rollingWindowSize)
                .collect(Collectors.toList());
        if (CollectionUtils.size(windowReadings) < rollingWindowSize) {
            windowReadings = List.of(reading);
        }

        int size = windowReadings.size();
        double sumPressure = 0;
        double sumTemperature = 0;
        double sumBattery = 0;
        for (TelemetryReading candidate : windowReadings) {
            sumPressure += candidate.getPressureBar();
            sumTemperature += candidate.getTemperatureCelsius();
            sumBattery += candidate.getBatteryPercent();
        }
        double averagePressure = size == 0 ? reading.getPressureBar() : sumPressure / size;
        double averageTemperature = size == 0 ? reading.getTemperatureCelsius() : sumTemperature / size;
        double averageBattery = size == 0 ? reading.getBatteryPercent() : sumBattery / size;
        return new TelemetryReading(reading.getDeviceId(), reading.getTimestamp(), reading.getSequenceNumber(),
                averagePressure, averageTemperature, averageBattery, reading.getReceivedAt());
    }
}
