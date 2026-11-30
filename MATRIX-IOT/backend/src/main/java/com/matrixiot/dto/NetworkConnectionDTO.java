
package com.matrixiot.dto;

import java.time.Instant;

public record NetworkConnectionDTO(
        Long sourceDeviceId,
        String sourceIp,
        Long destinationDeviceId,
        String destinationIp,
        String protocol,
        long packets,
        long bytes,
        long flowCount,
        Instant lastSeen
) {}
