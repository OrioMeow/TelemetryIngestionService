package com.smartvalve.adapter.out.mongo.repository;

import com.smartvalve.adapter.out.mongo.document.DeviceProfileDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Set;

public interface DeviceProfileMongoRepository extends MongoRepository<DeviceProfileDocument, String> {
    List<DeviceProfileDocument> findByDeviceIdIn(Set<String> deviceIds);
}
