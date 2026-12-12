package com.smartvalve.adapter.out.mongo.adapter;

import com.smartvalve.adapter.out.mongo.document.DeviceProfileDocument;
import com.smartvalve.adapter.out.mongo.repository.DeviceProfileMongoRepository;
import com.smartvalve.domain.model.deviceprofile.DeviceProfile;
import com.smartvalve.domain.port.out.DeviceProfilePort;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.Map;
import java.util.Set;
import java.util.Collections;
import java.util.stream.Collectors;

@Component
public class DeviceProfileMongoAdapter implements DeviceProfilePort {

    @Resource
    private DeviceProfileMongoRepository repository;

    @Override
    public Map<String, DeviceProfile> findByDeviceIds(Set<String> deviceIds) {
        if (CollectionUtils.isEmpty(deviceIds)) {
            return Collections.emptyMap();
        }
        return CollectionUtils.emptyIfNull(repository.findByDeviceIdIn(deviceIds)).stream()
                .collect(Collectors.toMap(DeviceProfileDocument::getDeviceId, this::toDomain));
    }

    private DeviceProfile toDomain(DeviceProfileDocument document) {
        return new DeviceProfile(
                document.getDeviceId(),
                document.getMaxPressureBar(),
                document.getMaxTemperatureCelsius(),
                document.getMinBatteryPercent());
    }
}
