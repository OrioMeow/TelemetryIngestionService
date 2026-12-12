package com.smartvalve.application.service;

import com.smartvalve.config.observability.SmartValveMetrics;
import com.smartvalve.domain.enums.*;
import com.smartvalve.domain.model.alertevent.AlertEvent;
import com.smartvalve.domain.model.alertevent.AlertRaisedEvent;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.alertstate.AlertStateUpdateResult;
import com.smartvalve.domain.model.alertstate.AlertStateKey;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryIdentity;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import com.smartvalve.domain.port.out.AlertEventPublisherPort;
import com.smartvalve.domain.port.out.AlertStatePort;
import com.smartvalve.domain.port.out.DeviceProfilePort;
import com.smartvalve.domain.port.out.TelemetryReadingPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessTelemetryServiceTest {
    @Mock
    private DeviceProfilePort deviceProfilePort;
    @Mock
    private TelemetryReadingPort telemetryReadingPort;
    @Mock
    private AlertStatePort alertStatePort;
    @Mock
    private AlertEventPublisherPort alertEventPublisherPort;
    @Mock
    private SmartValveMetrics metrics;
    @Mock
    private TelemetrySmoothingService telemetrySmoothingService;
    @Mock
    private AlertTransitionService alertTransitionService;
    @InjectMocks
    private ProcessTelemetryService service;

    private Map<String, DeviceProfile> deviceProfiles;

    @BeforeEach
    void setUp() {
        deviceProfiles = new LinkedHashMap<>();
        deviceProfiles.put("profile-valid-1", new DeviceProfile("profile-valid-1", 8.0, 60.0, 15));
        deviceProfiles.put("profile-valid-2", new DeviceProfile("profile-valid-2", 8.0, 60.0, 15));
        deviceProfiles.put("profile-invalid-1", new DeviceProfile("profile-invalid-1", 0.0, 60.0, 15));
        deviceProfiles.put("profile-invalid-2", new DeviceProfile("profile-invalid-2", -8.0, 60.0, 15));
        deviceProfiles.put("profile-invalid-3", new DeviceProfile("profile-invalid-3", Double.NaN, 60.0, 15));
        deviceProfiles.put("profile-invalid-4", new DeviceProfile("profile-invalid-4", 8.0, 0.0, 15));
        deviceProfiles.put("profile-invalid-5", new DeviceProfile("profile-invalid-5", 8.0, 60.0, 0));
        deviceProfiles.put("profile-invalid-6", new DeviceProfile("profile-invalid-6", 8.0, 60.0, 105));

        when(deviceProfilePort.findByDeviceIds(any())).thenAnswer(invocation -> {
            Set<String> deviceIds = invocation.getArgument(0);
            Map<String, DeviceProfile> matched = new LinkedHashMap<>();
            for (String deviceId : deviceIds) {
                if (deviceProfiles.containsKey(deviceId)) {
                    matched.put(deviceId, deviceProfiles.get(deviceId));
                }
            }
            return matched;
        });
        lenient().when(telemetrySmoothingService.smooth(any())).thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(alertTransitionService.calculate(any(), any(), any())).thenAnswer(invocation -> {
            List<TelemetryReading> readings = invocation.getArgument(0);
            Map<AlertStateKey, com.smartvalve.domain.model.alertstate.AlertState> existingStates = invocation.getArgument(2);
            return new AlertTransitionService().calculate(readings, deviceProfiles, existingStates);
        });
    }

    @Test
    void shouldDiscardWhenDeviceProfileDoesNotExist() {
        TelemetryReading reading = reading("profile-unknown-1", 1, 8.6, 41.2, 37);

        service.processBatch(Collections.singletonList(reading));

        verify(telemetryReadingPort, never()).saveAllIfNotExists(any());
        verify(alertStatePort, never()).findByKeys(any());
        verify(alertEventPublisherPort, never()).publishAll(any());
    }

    @Test
    void shouldDiscardReadingsWithInvalidProfiles() {
        List<TelemetryReading> readings = List.of(
                reading("profile-invalid-1", 1, 8.6, 41.2, 37),
                reading("profile-invalid-2", 1, 8.6, 41.2, 37),
                reading("profile-invalid-3", 1, 8.6, 41.2, 37),
                reading("profile-invalid-4", 1, 8.6, 41.2, 37),
                reading("profile-invalid-5", 1, 8.6, 41.2, 37),
                reading("profile-invalid-6", 1, 8.6, 41.2, 37));

        service.processBatch(readings);

        verify(telemetryReadingPort, never()).saveAllIfNotExists(any());
        verify(alertStatePort, never()).findByKeys(any());
        verify(alertEventPublisherPort, never()).publishAll(any());
    }

    @Test
    void shouldDiscardInvalidProfileDeviceAndStillProcessValidDeviceInSameBatch() {
        TelemetryReading invalidReading = reading("profile-invalid-1", 1, 8.6, 41.2, 37);
        TelemetryReading validReading = reading("profile-valid-1", 2, 8.6, 41.2, 37);

        when(telemetryReadingPort.saveAllIfNotExists(any())).thenReturn(Collections.singletonMap(validReading.identity(), SaveTelemetryResult.CREATED));
        when(alertStatePort.findByKeys(any())).thenReturn(Collections.emptyMap());
        when(alertStatePort.updateAllIfCurrent(any())).thenAnswer(invocation ->
                successfulUpdates(invocation.getArgument(0)));

        service.processBatch(List.of(invalidReading, validReading));

        ArgumentCaptor<List<TelemetryReading>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(telemetryReadingPort).saveAllIfNotExists(savedCaptor.capture());
        assertThat(savedCaptor.getValue()).extracting(TelemetryReading::getDeviceId).containsExactly("profile-valid-1");

        ArgumentCaptor<List<AlertEvent>> eventCaptor = ArgumentCaptor.forClass(List.class);
        verify(alertEventPublisherPort).publishAll(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).extracting(AlertEvent::getDeviceId).containsExactly("profile-valid-1");
        assertThat(eventCaptor.getValue()).extracting(AlertEvent::getRule).containsExactly(AlertRule.MAX_PRESSURE);
        assertThat(eventCaptor.getValue()).extracting(AlertEvent::getEventType).containsExactly(AlertEventType.ALERT_RAISED);
        assertThat(((AlertRaisedEvent) eventCaptor.getValue().get(0)).getSeverity()).isEqualTo(AlertSeverity.WARNING);
    }

    @Test
    void shouldSkipAlertFlowForDuplicateTelemetry() {
        TelemetryReading reading = reading("profile-valid-1", 1, 8.6, 41.2, 37);
        when(telemetryReadingPort.saveAllIfNotExists(any())).thenReturn(Collections.singletonMap(reading.identity(), SaveTelemetryResult.DUPLICATE));

        service.processBatch(Collections.singletonList(reading));

        ArgumentCaptor<List<TelemetryReading>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(telemetryReadingPort).saveAllIfNotExists(savedCaptor.capture());
        assertThat(savedCaptor.getValue()).extracting(TelemetryReading::getDeviceId).containsExactly("profile-valid-1");
        verify(alertStatePort, never()).findByKeys(any());
        verify(alertEventPublisherPort, never()).publishAll(any());
    }

    @Test
    void shouldDeduplicateSameIdentityWithinBatchBeforePersisting() {
        TelemetryReading first = reading("profile-valid-1", 1, 8.6, 41.2, 37);
        TelemetryReading duplicate = reading("profile-valid-1", 1, 9.2, 41.2, 37);
        when(telemetryReadingPort.saveAllIfNotExists(any()))
                .thenReturn(Collections.singletonMap(first.identity(), SaveTelemetryResult.CREATED));
        when(alertStatePort.findByKeys(any())).thenReturn(Collections.emptyMap());
        when(alertStatePort.updateAllIfCurrent(any())).thenAnswer(invocation ->
                successfulUpdates(invocation.getArgument(0)));

        service.processBatch(List.of(first, duplicate));

        ArgumentCaptor<List<TelemetryReading>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(telemetryReadingPort).saveAllIfNotExists(savedCaptor.capture());
        assertThat(savedCaptor.getValue()).hasSize(1);
        assertThat(savedCaptor.getValue().get(0).getPressureBar()).isEqualTo(8.6);
    }

    @Test
    void shouldPassEvaluationReadingsToTransitionService() {
        TelemetryReading clearsNothing = reading("profile-valid-1", 3, 7.0, 41.2, 37);
        TelemetryReading raisesPressure = reading("profile-valid-1", 1, 8.6, 41.2, 37);
        TelemetryReading clearsPressure = reading("profile-valid-1", 2, 7.0, 41.2, 37);
        TelemetryReading smoothedRaisesPressure = reading("profile-valid-1", 1, 8.8, 41.2, 37);
        TelemetryReading smoothedClearsPressure = reading("profile-valid-1", 2, 7.0, 41.2, 37);
        TelemetryReading smoothedClearsNothing = reading("profile-valid-1", 3, 7.0, 41.2, 37);
        Map<TelemetryIdentity, SaveTelemetryResult> saveResults = new LinkedHashMap<>();
        saveResults.put(clearsNothing.identity(), SaveTelemetryResult.CREATED);
        saveResults.put(raisesPressure.identity(), SaveTelemetryResult.CREATED);
        saveResults.put(clearsPressure.identity(), SaveTelemetryResult.CREATED);
        when(telemetryReadingPort.saveAllIfNotExists(any())).thenReturn(saveResults);
        when(telemetrySmoothingService.smooth(any())).thenReturn(
                List.of(smoothedClearsNothing, smoothedRaisesPressure, smoothedClearsPressure));
        when(alertStatePort.findByKeys(any())).thenReturn(Collections.emptyMap());
        when(alertStatePort.updateAllIfCurrent(any())).thenAnswer(invocation ->
                successfulUpdates(invocation.getArgument(0)));

        service.processBatch(List.of(clearsNothing, raisesPressure, clearsPressure));

        ArgumentCaptor<List<AlertStateTransition>> transitionCaptor = ArgumentCaptor.forClass(List.class);
        verify(alertStatePort).updateAllIfCurrent(transitionCaptor.capture());
        assertThat(transitionCaptor.getValue()).extracting(AlertStateTransition::getSequenceNumber)
                .containsExactly(1L, 2L);

        ArgumentCaptor<List<AlertEvent>> eventCaptor = ArgumentCaptor.forClass(List.class);
        verify(alertEventPublisherPort).publishAll(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).extracting(AlertEvent::getEventType)
                .containsExactly(AlertEventType.ALERT_RAISED, AlertEventType.ALERT_CLEARED);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<TelemetryReading>> builderReadingsCaptor = ArgumentCaptor.forClass(List.class);
        verify(alertTransitionService).calculate(builderReadingsCaptor.capture(), any(), any());
        assertThat(builderReadingsCaptor.getValue())
                .containsExactly(smoothedClearsNothing, smoothedRaisesPressure, smoothedClearsPressure);
    }

    @Test
    void shouldProcessMixedBatchAndSkipOnlyDuplicateTelemetry() {
        TelemetryReading duplicate = reading("profile-valid-1", 1, 8.6, 41.2, 37);
        TelemetryReading alertBattery = reading("profile-valid-1", 2, 1.7, 41.2, 7);
        TelemetryReading alertTemperature = reading("profile-valid-2", 1, 6.8, 61.5, 37);
        Map<TelemetryIdentity, SaveTelemetryResult> saveResults = new LinkedHashMap<>();
        saveResults.put(duplicate.identity(), SaveTelemetryResult.DUPLICATE);
        saveResults.put(alertBattery.identity(), SaveTelemetryResult.CREATED);
        saveResults.put(alertTemperature.identity(), SaveTelemetryResult.CREATED);
        when(telemetryReadingPort.saveAllIfNotExists(any())).thenReturn(saveResults);
        when(alertStatePort.findByKeys(any())).thenReturn(Collections.emptyMap());
        when(alertStatePort.updateAllIfCurrent(any())).thenAnswer(invocation ->
                successfulUpdates(invocation.getArgument(0)));

        service.processBatch(List.of(duplicate, alertBattery, alertTemperature));

        ArgumentCaptor<List<AlertEvent>> eventCaptor = ArgumentCaptor.forClass(List.class);
        verify(alertEventPublisherPort).publishAll(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).extracting(AlertEvent::getDeviceId)
                .containsExactlyInAnyOrder("profile-valid-1", "profile-valid-2");
        assertThat(eventCaptor.getValue()).extracting(AlertEvent::getRule)
                .containsExactlyInAnyOrder(AlertRule.MIN_BATTERY, AlertRule.MAX_TEMPERATURE);
    }

    @Test
    void shouldPublishOnlySuccessfulUpdatesFromBatchTransitions() {
        TelemetryReading pressureReading = reading("profile-valid-1", 1, 8.6, 41.2, 37);
        TelemetryReading temperatureReading = reading("profile-valid-2", 1, 6.8, 61.5, 37);
        Map<TelemetryIdentity, SaveTelemetryResult> saveResults = new LinkedHashMap<>();
        saveResults.put(pressureReading.identity(), SaveTelemetryResult.CREATED);
        saveResults.put(temperatureReading.identity(), SaveTelemetryResult.CREATED);
        when(telemetryReadingPort.saveAllIfNotExists(any())).thenReturn(saveResults);
        when(alertStatePort.findByKeys(any())).thenReturn(Collections.emptyMap());
        when(alertStatePort.updateAllIfCurrent(any())).thenAnswer(invocation -> {
            List<AlertStateTransition> transitions = invocation.getArgument(0);
            return List.of(
                    new AlertStateUpdateResult(transitions.get(0), true),
                    new AlertStateUpdateResult(transitions.get(1), false));
        });

        service.processBatch(List.of(pressureReading, temperatureReading));

        ArgumentCaptor<List<AlertEvent>> eventCaptor = ArgumentCaptor.forClass(List.class);
        verify(alertEventPublisherPort).publishAll(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).hasSize(1);
        assertThat(eventCaptor.getValue().get(0).getRule()).isEqualTo(AlertRule.MAX_PRESSURE);
        assertThat(((AlertRaisedEvent) eventCaptor.getValue().get(0)).getSeverity()).isEqualTo(AlertSeverity.WARNING);
    }

    @Test
    void shouldNotSmoothDuplicateTelemetry() {
        TelemetryReading reading = reading("profile-valid-1", 1, 8.6, 41.2, 37);
        when(telemetryReadingPort.saveAllIfNotExists(any()))
                .thenReturn(Collections.singletonMap(reading.identity(), SaveTelemetryResult.DUPLICATE));

        service.processBatch(Collections.singletonList(reading));

        verify(telemetrySmoothingService, never()).smooth(any());
    }

    private TelemetryReading reading(String deviceId, long sequenceNumber, double pressure, double temperature, int battery) {
        Instant now = Instant.parse("2026-09-04T10:15:30Z");
        return new TelemetryReading(deviceId, now.plusSeconds(sequenceNumber), sequenceNumber, pressure, temperature, battery, now);
    }

    private List<AlertStateUpdateResult> successfulUpdates(List<AlertStateTransition> transitions) {
        return transitions.stream()
                .map(transition -> new AlertStateUpdateResult(transition, true))
                .collect(Collectors.toList());
    }
}
