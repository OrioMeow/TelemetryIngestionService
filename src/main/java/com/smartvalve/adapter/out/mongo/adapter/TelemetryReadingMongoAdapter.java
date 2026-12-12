package com.smartvalve.adapter.out.mongo.adapter;

import com.mongodb.bulk.BulkWriteResult;
import com.mongodb.bulk.BulkWriteUpsert;
import com.smartvalve.adapter.out.mongo.document.TelemetryReadingDocument;
import com.smartvalve.domain.enums.SaveTelemetryResult;
import com.smartvalve.domain.model.telemetry.TelemetryIdentity;
import com.smartvalve.domain.model.telemetry.TelemetryReading;
import com.smartvalve.domain.port.out.TelemetryReadingPort;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.Collections;

@Component
public class TelemetryReadingMongoAdapter implements TelemetryReadingPort {

    @Resource
    private MongoTemplate mongoTemplate;

    @Override
    public Map<TelemetryIdentity, SaveTelemetryResult> saveAllIfNotExists(List<TelemetryReading> readings) {
        if (CollectionUtils.isEmpty(readings)) {
            return Collections.emptyMap();
        }

        BulkOperations bulk = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, "telemetry_readings");
        for (TelemetryReading reading : readings) {
            Query query = Query.query(Criteria
                    .where("deviceId").is(reading.getDeviceId())
                    .and("sequenceNumber").is(reading.getSequenceNumber()));
            Update update = new Update()
                    .setOnInsert("deviceId", reading.getDeviceId())
                    .setOnInsert("timestamp", reading.getTimestamp())
                    .setOnInsert("sequenceNumber", reading.getSequenceNumber())
                    .setOnInsert("pressureBar", reading.getPressureBar())
                    .setOnInsert("temperatureCelsius", reading.getTemperatureCelsius())
                    .setOnInsert("batteryPercent", reading.getBatteryPercent())
                    .setOnInsert("receivedAt", reading.getReceivedAt());
            bulk.upsert(query, update);
        }
        BulkWriteResult result = bulk.execute();

        Set<Integer> createdIndexes = result.getUpserts().stream()
                .map(BulkWriteUpsert::getIndex).collect(Collectors.toSet());

        Map<TelemetryIdentity, SaveTelemetryResult> results = new LinkedHashMap<>();
        for (int i = 0; i < readings.size(); i++) {
            TelemetryReading reading = readings.get(i);
            results.put(reading.identity(), createdIndexes.contains(i)
                    ? SaveTelemetryResult.CREATED
                    : SaveTelemetryResult.DUPLICATE);
        }
        return results;
    }

    @Override
    public List<TelemetryReading> findLatestByDeviceIdAndSequenceNumber(String deviceId, long sequenceNumber, int limit) {
        if (limit <= 0) {
            return Collections.emptyList();
        }
        Query query = Query.query(Criteria
                        .where("deviceId").is(deviceId)
                        .and("sequenceNumber").lte(sequenceNumber))
                .with(Sort.by(Sort.Direction.DESC, "sequenceNumber"))
                .limit(limit);
        return mongoTemplate.find(query, TelemetryReadingDocument.class).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    private TelemetryReading toDomain(TelemetryReadingDocument document) {
        return new TelemetryReading(
                document.getDeviceId(),
                document.getTimestamp(),
                document.getSequenceNumber(),
                document.getPressureBar(),
                document.getTemperatureCelsius(),
                document.getBatteryPercent(),
                document.getReceivedAt());
    }
}
