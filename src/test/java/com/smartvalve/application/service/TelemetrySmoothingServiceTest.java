package com.smartvalve.application.service;

import com.smartvalve.domain.model.telemetry.TelemetryReading;
import com.smartvalve.domain.port.out.TelemetryReadingPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelemetrySmoothingServiceTest {

    @Mock
    private TelemetryReadingPort telemetryReadingPort;
    @InjectMocks
    private TelemetrySmoothingService service;

    @Test
    void shouldSuppressSinglePressureSpikeWhenRollingAverageIsNormal() {
        TelemetryReading reading = reading("profile-valid-1", 5, 10.0, 41.2, 37);
        when(telemetryReadingPort.findLatestByDeviceIdAndSequenceNumber("profile-valid-1", 5, 5))
                .thenReturn(List.of(
                        reading("profile-valid-1", 1, 6.0, 41.2, 37),
                        reading("profile-valid-1", 2, 6.0, 41.2, 37),
                        reading("profile-valid-1", 3, 6.0, 41.2, 37),
                        reading("profile-valid-1", 4, 6.0, 41.2, 37),
                        reading));

        List<TelemetryReading> smoothed = service.smooth(List.of(reading));

        assertThat(smoothed).hasSize(1);
        assertThat(smoothed.get(0).getPressureBar()).isEqualTo(6.8);
    }

    @Test
    void shouldUseOriginalReadingWhenRollingWindowIsNotFull() {
        TelemetryReading first = reading("profile-valid-1", 1, 6.8, 41.2, 37);
        TelemetryReading second = reading("profile-valid-1", 2, 8.6, 41.2, 37);
        when(telemetryReadingPort.findLatestByDeviceIdAndSequenceNumber("profile-valid-1", 2, 6))
                .thenReturn(List.of(first, second));

        List<TelemetryReading> smoothed = service.smooth(List.of(first, second));

        assertThat(smoothed).extracting(TelemetryReading::getPressureBar).containsExactly(6.8, 8.6);
        verify(telemetryReadingPort, times(1))
                .findLatestByDeviceIdAndSequenceNumber("profile-valid-1", 2, 6);
    }

    @Test
    void shouldEvaluateSameDeviceBatchAgainstEachFullReadingsOwnWindow() {
        TelemetryReading first = reading("profile-valid-1", 1, 6.0, 41.2, 37);
        TelemetryReading second = reading("profile-valid-1", 2, 6.0, 41.2, 37);
        TelemetryReading third = reading("profile-valid-1", 3, 6.0, 41.2, 37);
        TelemetryReading fourth = reading("profile-valid-1", 4, 6.0, 41.2, 37);
        TelemetryReading fifth = reading("profile-valid-1", 5, 6.0, 41.2, 37);
        TelemetryReading sixth = reading("profile-valid-1", 6, 10.0, 41.2, 37);
        TelemetryReading seventh = reading("profile-valid-1", 7, 10.0, 41.2, 37);
        TelemetryReading eighth = reading("profile-valid-1", 8, 10.0, 41.2, 37);
        TelemetryReading ninth = reading("profile-valid-1", 9, 10.0, 41.2, 37);
        when(telemetryReadingPort.findLatestByDeviceIdAndSequenceNumber("profile-valid-1", 9, 13))
                .thenReturn(List.of(ninth, eighth, seventh, sixth, fifth, fourth, third, second, first));

        List<TelemetryReading> smoothed = service.smooth(
                List.of(ninth, third, first, eighth, second, seventh, fourth, sixth, fifth));

        assertThat(smoothed).extracting(TelemetryReading::getSequenceNumber)
                .containsExactly(9L, 3L, 1L, 8L, 2L, 7L, 4L, 6L, 5L);
        assertThat(smoothed.stream().filter(reading -> reading.getSequenceNumber() == 8).findFirst())
                .get().extracting(TelemetryReading::getPressureBar).isEqualTo(42.0 / 5.0);
        verify(telemetryReadingPort, times(1))
                .findLatestByDeviceIdAndSequenceNumber("profile-valid-1", 9, 13);
    }

    @Test
    void shouldUseOriginalReadingsWhenRollingWindowSizeIsNotPositive() {
        ReflectionTestUtils.setField(service, "rollingWindowSize", 0);
        TelemetryReading reading = reading("profile-valid-1", 1, 10.0, 41.2, 37);

        List<TelemetryReading> smoothed = service.smooth(List.of(reading));

        assertThat(smoothed).containsExactly(reading);
        verify(telemetryReadingPort, never()).findLatestByDeviceIdAndSequenceNumber("profile-valid-1", 1, 5);
    }

    private TelemetryReading reading(String deviceId, long sequenceNumber, double pressure, double temperature, int battery) {
        Instant now = Instant.parse("2026-09-04T10:15:30Z");
        return new TelemetryReading(deviceId, now.plusSeconds(sequenceNumber), sequenceNumber, pressure, temperature, battery, now);
    }
}
