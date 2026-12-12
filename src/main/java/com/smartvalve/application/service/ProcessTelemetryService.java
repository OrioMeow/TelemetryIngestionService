package com.smartvalve.application.service;

import com.smartvalve.config.observability.SmartValveMetrics;
import com.smartvalve.domain.enums.AlertRule;
import com.smartvalve.domain.enums.SaveTelemetryResult;
import com.smartvalve.domain.model.alertevent.AlertEvent;
import com.smartvalve.domain.model.alertstate.AlertState;
import com.smartvalve.domain.model.alertstate.AlertStateKey;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.alertstate.AlertStateUpdateResult;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryIdentity;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import com.smartvalve.domain.port.in.TelemetryProcessorPort;
import com.smartvalve.domain.port.out.AlertEventPublisherPort;
import com.smartvalve.domain.port.out.AlertStatePort;
import com.smartvalve.domain.port.out.DeviceProfilePort;
import com.smartvalve.domain.port.out.TelemetryReadingPort;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static com.smartvalve.domain.enums.InvalidMessageReason.DEVICE_PROFILE_NOT_FOUND;
import static com.smartvalve.domain.enums.InvalidMessageReason.INVALID_DEVICE_PROFILE;

@Slf4j
@Service
public class ProcessTelemetryService implements TelemetryProcessorPort {

    @Resource
    private DeviceProfilePort deviceProfilePort;
    @Resource
    private TelemetryReadingPort telemetryReadingPort;
    @Resource
    private AlertStatePort alertStatePort;
    @Resource
    private AlertEventPublisherPort alertEventPublisherPort;
    @Resource
    private SmartValveMetrics metrics;
    @Resource
    private TelemetrySmoothingService telemetrySmoothingService;
    @Resource
    private AlertTransitionService alertTransitionService;

    @Override
    public void processBatch(List<TelemetryReading> readings) {
        if (CollectionUtils.isEmpty(readings)) {
            return;
        }

        List<TelemetryReading> uniqueReadings = deduplicateInput(readings);
        Set<String> deviceIds = uniqueReadings.stream().map(TelemetryReading::getDeviceId).collect(Collectors.toSet());
        Map<String, DeviceProfile> profiles = deviceProfilePort.findByDeviceIds(deviceIds);

        List<TelemetryReading> processableReadings = uniqueReadings.stream()
                .filter(reading -> hasProfile(reading, profiles)).toList();
        if (CollectionUtils.isEmpty(processableReadings)) {
            return;
        }

        Map<TelemetryIdentity, SaveTelemetryResult> saveResults = telemetryReadingPort.saveAllIfNotExists(processableReadings);
        List<TelemetryReading> createdReadings = processableReadings.stream()
                .filter(reading -> saveResults.get(reading.identity()) == SaveTelemetryResult.CREATED).toList();
        if (CollectionUtils.isEmpty(createdReadings)) {
            return;
        }

        List<TelemetryReading> evaluationReadings = telemetrySmoothingService.smooth(createdReadings);
        Set<AlertStateKey> stateKeys = buildStateKeys(evaluationReadings);
        Map<AlertStateKey, AlertState> existingStates = alertStatePort.findByKeys(stateKeys);
        List<AlertStateTransition> transitions = alertTransitionService.calculate(evaluationReadings, profiles, existingStates);
        if (CollectionUtils.isEmpty(transitions)) {
            return;
        }

        List<AlertEvent> eventsToPublish = alertStatePort.updateAllIfCurrent(transitions).stream()
                .filter(AlertStateUpdateResult::isUpdated)
                .map(result -> result.getTransition().getEvent())
                .collect(Collectors.toList());
        alertEventPublisherPort.publishAll(eventsToPublish);
        metrics.countPublishedAlert(eventsToPublish);
    }

    private List<TelemetryReading> deduplicateInput(List<TelemetryReading> readings) {
        Map<TelemetryIdentity, TelemetryReading> byIdentity = new LinkedHashMap<>();
        for (TelemetryReading reading : readings) {
            byIdentity.putIfAbsent(reading.identity(), reading);
        }
        return new ArrayList<>(byIdentity.values());
    }

    private boolean hasProfile(TelemetryReading reading, Map<String, DeviceProfile> profiles) {
        DeviceProfile profile = profiles.get(reading.getDeviceId());
        if (profile == null) {
            log.warn("Discard reading because {}: deviceId={}, sequenceNumber={}",
                    DEVICE_PROFILE_NOT_FOUND, reading.getDeviceId(), reading.getSequenceNumber());
            metrics.countInvalidTelemetry(DEVICE_PROFILE_NOT_FOUND.name());
            return false;
        }
        if (!isValidProfile(profile)) {
            log.warn("Discard reading because {}: deviceId={}, sequenceNumber={}, maxPressureBar={}, maxTemperatureCelsius={}, minBatteryPercent={}",
                    INVALID_DEVICE_PROFILE, reading.getDeviceId(), reading.getSequenceNumber(),
                    profile.getMaxPressureBar(), profile.getMaxTemperatureCelsius(), profile.getMinBatteryPercent());
            metrics.countInvalidTelemetry(INVALID_DEVICE_PROFILE.name());
            return false;
        }
        return true;
    }

    private boolean isValidProfile(DeviceProfile profile) {
        return Double.isFinite(profile.getMaxPressureBar()) && profile.getMaxPressureBar() > 0
                && Double.isFinite(profile.getMaxTemperatureCelsius()) && profile.getMaxTemperatureCelsius() > 0
                && profile.getMinBatteryPercent() >= 1 && profile.getMinBatteryPercent() <= 100;
    }

    private Set<AlertStateKey> buildStateKeys(List<TelemetryReading> readings) {
        Set<AlertStateKey> keys = new HashSet<>();
        for (TelemetryReading reading : readings) {
            for (AlertRule rule : AlertRule.values()) {
                keys.add(new AlertStateKey(reading.getDeviceId(), rule));
            }
        }
        return keys;
    }

}
