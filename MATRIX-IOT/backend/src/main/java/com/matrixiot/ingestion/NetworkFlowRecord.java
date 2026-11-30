package com.matrixiot.ingestion;

import java.time.Instant;

public record NetworkFlowRecord(
        Instant timestamp,
        String sourceIpAddress,
        String destinationIpAddress,
        String protocol,
        int sourcePort,
        int destinationPort,
        long packets,
        long bytes
) {
    public Instant windowStart() {
        long minuteMillis = 60_000L;
        long rounded = Math.floorDiv(
                timestamp.toEpochMilli(),
                minuteMillis
        ) * minuteMillis;

        return Instant.ofEpochMilli(rounded);
    }
}