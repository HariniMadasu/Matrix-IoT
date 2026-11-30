package com.matrixiot.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.matrixiot.model.DeviceObservation;

@Repository
public interface ObservationRepository
        extends JpaRepository<DeviceObservation, Long> {

    // Retrieve all observations belonging to a device.
    List<DeviceObservation> findByDeviceId(Long deviceId);

    // Retrieve observations belonging to a device in time order.
    List<DeviceObservation>
    findByDeviceIdOrderByWindowStartAsc(Long deviceId);

    // Count observations for a particular dataset.
    long countBySourceDataset(String sourceDataset);
}
