package com.smartvalve.application.service;

import com.smartvalve.config.observability.SmartValveMetrics;
import com.smartvalve.domain.enums.SaveTelemetryResult;
import com.smartvalve.domain.model.alertstate.AlertStateTransition;
import com.smartvalve.domain.model.alertstate.AlertStateUpdateResult;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import com.smartvalve.domain.port.out.AlertEventPublisherPort;
import com.smartvalve.domain.port.out.AlertStatePort;
import com.smartvalve.domain.port.out.DeviceProfilePort;
import com.smartvalve.domain.port.out.TelemetryReadingPort;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessTelemetryServiceMetricsTest {

    @Mock
    private DeviceProfilePort deviceProfilePort;
    @Mock
    private TelemetryReadingPort telemetryReadingPort;
    @Mock
    private AlertStatePort alertStatePort;
    @Mock
    private AlertEventPublisherPort alertEventPublisherPort;
    @Mock
    private TelemetrySmoothingService telemetrySmoothingService;
    @Mock
    private AlertTransitionService alertTransitionService;

    private ProcessTelemetryService service;
    private SimpleMeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        service = new ProcessTelemetryService();
        meterRegistry = new SimpleMeterRegistry();
        ReflectionTestUtils.setField(service, "deviceProfilePort", deviceProfilePort);
        ReflectionTestUtils.setField(service, "telemetryReadingPort", telemetryReadingPort);
        ReflectionTestUtils.setField(service, "alertStatePort", alertStatePort);
        ReflectionTestUtils.setField(service, "alertEventPublisherPort", alertEventPublisherPort);
        ReflectionTestUtils.setField(service, "telemetrySmoothingService", telemetrySmoothingService);
        ReflectionTestUtils.setField(service, "alertTransitionService", alertTransitionService);
        ReflectionTestUtils.setField(service, "metrics", new SmartValveMetrics(meterRegistry));
        when(telemetrySmoothingService.smooth(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(alertTransitionService.calculate(any(), any(), any())).thenAnswer(invocation ->
                new AlertTransitionService().calculate(invocation.getArgument(0), invocation.getArgument(1), invocation.getArgument(2)));
    }

    @Test
    void shouldCountProfileInvalidAndPublishedAlertEvents() {
        TelemetryReading missingProfile = reading("profile-missing", 1, 8.6);
        TelemetryReading invalidProfile = reading("profile-invalid", 1, 8.6);
        TelemetryReading duplicate = reading("profile-valid", 1, 8.6);
        TelemetryReading created = reading("profile-valid", 2, 8.7);
        when(deviceProfilePort.findByDeviceIds(any())).thenReturn(Map.of(
                "profile-invalid", new DeviceProfile("profile-invalid", 0.0, 60.0, 15),
                "profile-valid", new DeviceProfile("profile-valid", 8.0, 60.0, 15)));
        when(telemetryReadingPort.saveAllIfNotExists(any())).thenReturn(Map.of(
                duplicate.identity(), SaveTelemetryResult.DUPLICATE,
                created.identity(), SaveTelemetryResult.CREATED));
        when(alertStatePort.findByKeys(any())).thenReturn(Collections.emptyMap());
        when(alertStatePort.updateAllIfCurrent(any())).thenAnswer(invocation -> {
            List<AlertStateTransition> transitions = invocation.getArgument(0);
            return transitions.stream().map(transition -> new AlertStateUpdateResult(transition, true)).collect(Collectors.toList());
        });

        service.processBatch(List.of(missingProfile, invalidProfile, duplicate, created));

        assertThat(meterRegistry.counter("smartvalve.telemetry.invalid", "reason", "DEVICE_PROFILE_NOT_FOUND").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter("smartvalve.telemetry.invalid", "reason", "INVALID_DEVICE_PROFILE").count()).isEqualTo(1.0);
        assertThat(meterRegistry.counter("smartvalve.alerts.published", "eventType", "ALERT_RAISED").count()).isEqualTo(1.0);
    }

    private TelemetryReading reading(String deviceId, long sequenceNumber, double pressure) {
        Instant now = Instant.parse("2026-09-04T10:15:30Z");
        return new TelemetryReading(deviceId, now.plusSeconds(sequenceNumber), sequenceNumber, pressure, 41.2, 37, now);
    }
}
