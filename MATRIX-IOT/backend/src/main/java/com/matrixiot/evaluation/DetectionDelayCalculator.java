package com.matrixiot.evaluation;

import java.util.ArrayList;
import java.util.List;

public class DetectionDelayCalculator {

    public DetectionDelayResult calculate(
            List<DetectionEvent> events
    ) {

        if (events == null) {
            throw new IllegalArgumentException(
                    "Detection events cannot be null."
            );
        }

        List<Long> delays = new ArrayList<>();

        int missedAttacks = 0;

        for (DetectionEvent event : events) {

            if (event == null || event.attackStartMillis() < 0) {
                throw new IllegalArgumentException(
                        "Invalid detection event."
                );
            }

            if (event.detectedAtMillis() == null) {
                missedAttacks++;
                continue;
            }

            if (event.detectedAtMillis() < event.attackStartMillis()) {
                throw new IllegalArgumentException(
                        "Detection cannot occur before the attack start."
                );
            }

            delays.add(
                    event.detectedAtMillis()
                            - event.attackStartMillis()
            );
        }

        if (delays.isEmpty()) {
            return new DetectionDelayResult(
                    0.0,
                    0L,
                    0L,
                    0,
                    missedAttacks
            );
        }

        long total = 0L;
        long minimum = Long.MAX_VALUE;
        long maximum = Long.MIN_VALUE;

        for (long delay : delays) {

            total = Math.addExact(total, delay);

            minimum = Math.min(minimum, delay);
            maximum = Math.max(maximum, delay);
        }

        return new DetectionDelayResult(
                (double) total / delays.size(),
                minimum,
                maximum,
                delays.size(),
                missedAttacks
        );
    }

    public record DetectionEvent(
            long attackStartMillis,
            Long detectedAtMillis
    ) {}

    public record DetectionDelayResult(
            double averageDelayMillis,
            long minimumDelayMillis,
            long maximumDelayMillis,
            int detectedAttacks,
            int missedAttacks
    ) {}
}