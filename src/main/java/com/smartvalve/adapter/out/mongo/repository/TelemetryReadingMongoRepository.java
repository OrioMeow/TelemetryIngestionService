package com.smartvalve.adapter.out.mongo.repository;

import com.smartvalve.adapter.out.mongo.document.TelemetryReadingDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface TelemetryReadingMongoRepository extends MongoRepository<TelemetryReadingDocument, String> {
}
