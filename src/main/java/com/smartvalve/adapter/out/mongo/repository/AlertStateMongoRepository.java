package com.smartvalve.adapter.out.mongo.repository;

import com.smartvalve.adapter.out.mongo.document.AlertStateDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AlertStateMongoRepository extends MongoRepository<AlertStateDocument, String> {
}
