
package com.matrixiot.dto;

import java.time.Instant;

public record DeviceDTO(
        Long id,
        String externalDeviceId,
        String deviceName,
        String deviceType,
        String manufacturer,
        String ipAddress,
        String macAddress,
        String networkZone,
        String status,
        Instant firstSeen,
        Instant lastSeen,
        Instant createdAt,
        Instant updatedAt
) {
}
