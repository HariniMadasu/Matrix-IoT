package com.matrixiot.graph;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CommunicationAnalyzer {

    public List<WeightedCommunication> analyze(
            List<Communication> communications
    ) {

        if (communications == null) {
            throw new IllegalArgumentException(
                    "Communication list cannot be null."
            );
        }

        Map<String, Aggregate> aggregates = new HashMap<>();

        for (Communication communication : communications) {

            validate(communication);

            String key = communication.sourceDevice()
                    + "->"
                    + communication.destinationDevice();

            Aggregate aggregate = aggregates.computeIfAbsent(
                    key,
                    ignored -> new Aggregate(
                            communication.sourceDevice(),
                            communication.destinationDevice()
                    )
            );

            aggregate.bytes += communication.bytes();
            aggregate.packets += communication.packets();
            aggregate.flows += communication.flowCount();
        }

        double maximum = 0.0;

        for (Aggregate aggregate : aggregates.values()) {

            aggregate.rawWeight = Math.log1p(
                    aggregate.bytes
                            + aggregate.packets
                            + aggregate.flows
            );

            maximum = Math.max(maximum, aggregate.rawWeight);
        }

        List<WeightedCommunication> result = new ArrayList<>();

        for (Aggregate aggregate : aggregates.values()) {

            double weight = maximum == 0.0
                    ? 0.0
                    : aggregate.rawWeight / maximum;

            result.add(new WeightedCommunication(
                    aggregate.source,
                    aggregate.destination,
                    aggregate.bytes,
                    aggregate.packets,
                    aggregate.flows,
                    weight
            ));
        }

        return result;
    }

    private void validate(Communication communication) {

        if (communication == null
                || communication.sourceDevice() == null
                || communication.destinationDevice() == null
                || communication.sourceDevice().isBlank()
                || communication.destinationDevice().isBlank()) {
            throw new IllegalArgumentException(
                    "Communication must have valid source and destination IDs."
            );
        }

        if (communication.bytes() < 0
                || communication.packets() < 0
                || communication.flowCount() < 0) {
            throw new IllegalArgumentException(
                    "Communication statistics cannot be negative."
            );
        }
    }

    public record Communication(
            String sourceDevice,
            String destinationDevice,
            long bytes,
            long packets,
            long flowCount
    ) {}

    public record WeightedCommunication(
            String sourceDevice,
            String destinationDevice,
            long bytes,
            long packets,
            long flowCount,
            double weight
    ) {}

    private static class Aggregate {

        private final String source;
        private final String destination;

        private long bytes;
        private long packets;
        private long flows;
        private double rawWeight;

        private Aggregate(String source, String destination) {
            this.source = source;
            this.destination = destination;
        }
    }
}