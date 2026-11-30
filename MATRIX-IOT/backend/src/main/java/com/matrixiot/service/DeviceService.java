
package com.matrixiot.service;

import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.matrixiot.dto.DeviceDTO;
import com.matrixiot.model.Device;
import com.matrixiot.repository.DeviceRepository;

@Service
public class DeviceService {

    private final DeviceRepository deviceRepository;

    public DeviceService(DeviceRepository deviceRepository) {
        this.deviceRepository = deviceRepository;
    }

    @Transactional(readOnly = true)
    public List<DeviceDTO> getAllDevices() {

        return deviceRepository.findAll()
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<DeviceDTO> getDeviceById(Long id) {

        return deviceRepository.findById(id)
                .map(this::convertToDTO);
    }

    private DeviceDTO convertToDTO(Device device) {

        return new DeviceDTO(
                device.getId(),
                device.getExternalDeviceId(),
                device.getDeviceName(),
                device.getDeviceType(),
                device.getManufacturer(),
                device.getIpAddress(),
                device.getMacAddress(),
                device.getNetworkZone(),
                device.getStatus(),
                device.getFirstSeen(),
                device.getLastSeen(),
                device.getCreatedAt(),
                device.getUpdatedAt()
        );
    }
}
