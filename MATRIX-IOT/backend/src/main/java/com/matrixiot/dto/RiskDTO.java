package com.matrixiot.dto;

import java.time.Instant;
import java.util.List;

public record RiskDTO(
        Long deviceId,
        String externalDeviceId,
        Double trustScore,
        boolean trustAvailable,
        Double directExposure,
        Double multiHopExposure,
        Double exposureScore,
        Integer analysisDepth,
        List<String> contributingDevices,
        Instant assessedAt,
        String explanation
) {
}