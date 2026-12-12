package com.smartvalve.adapter.out.mongo.adapter;

import com.smartvalve.adapter.out.mongo.document.TelemetryReadingDocument;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelemetryReadingMongoAdapterTest {

    @Mock
    private MongoTemplate mongoTemplate;
    @InjectMocks
    private TelemetryReadingMongoAdapter adapter;

    @Test
    void shouldQueryLatestReadingsAtOrBeforeSequenceNumber() {
        TelemetryReadingDocument older = document(9, 7.0);
        TelemetryReadingDocument current = document(10, 8.0);
        when(mongoTemplate.find(any(Query.class), eq(TelemetryReadingDocument.class)))
                .thenReturn(List.of(current, older));

        List<TelemetryReading> readings = adapter.findLatestByDeviceIdAndSequenceNumber("valve-1042", 10, 2);

        ArgumentCaptor<Query> queryCaptor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(queryCaptor.capture(), eq(TelemetryReadingDocument.class));
        assertThat(queryCaptor.getValue().getQueryObject().toJson())
                .contains("deviceId", "valve-1042", "sequenceNumber", "$lte", "10");
        assertThat(queryCaptor.getValue().getLimit()).isEqualTo(2);
        assertThat(readings).extracting(TelemetryReading::getSequenceNumber).containsExactly(10L, 9L);
    }

    @Test
    void shouldReturnEmptyAndSkipMongoWhenLimitIsNotPositive() {
        assertThat(adapter.findLatestByDeviceIdAndSequenceNumber("valve-1042", 10, 0)).isEmpty();

        verify(mongoTemplate, never()).find(any(Query.class), eq(TelemetryReadingDocument.class));
    }

    private TelemetryReadingDocument document(long sequenceNumber, double pressure) {
        TelemetryReadingDocument document = new TelemetryReadingDocument();
        document.setDeviceId("valve-1042");
        document.setTimestamp(Instant.parse("2026-09-04T10:15:30Z").plusSeconds(sequenceNumber));
        document.setSequenceNumber(sequenceNumber);
        document.setPressureBar(pressure);
        document.setTemperatureCelsius(41.2);
        document.setBatteryPercent(37);
        document.setReceivedAt(Instant.parse("2026-09-04T10:15:30Z"));
        return document;
    }
}
