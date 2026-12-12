package com.smartvalve.domain.port.out;

import com.smartvalve.domain.model.deviceprofile.DeviceProfile;

import java.util.Map;
import java.util.Set;

public interface DeviceProfilePort {

    Map<String, DeviceProfile> findByDeviceIds(Set<String> deviceIds);
}
