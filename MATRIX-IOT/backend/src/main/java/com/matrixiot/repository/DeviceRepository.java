package com.matrixiot.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.matrixiot.model.Device;

@Repository
public interface DeviceRepository
        extends JpaRepository<Device, Long> {

    // Find a device using its unique external identifier.
    Optional<Device> findByExternalDeviceId(
            String externalDeviceId
    );

    // Check whether a device already exists.
    boolean existsByExternalDeviceId(
            String externalDeviceId
    );

    // Find a device using its IP address.
    Optional<Device> findByIpAddress(String ipAddress);
}
