
package com.matrixiot.ingestion;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;

import com.matrixiot.service.NetworkCommunicationPersistenceService;
import com.matrixiot.service.ObservationPersistenceService;

@Service
public class DatasetImporter {

    private static final int PERSISTENCE_BATCH_SIZE = 500;

    private final CSVParser csvParser;
    private final DataValidator dataValidator;
    private final ObservationPersistenceService persistenceService;
    private final NetworkCommunicationPersistenceService
            communicationPersistenceService;

    public DatasetImporter(
            ObservationPersistenceService persistenceService,
            NetworkCommunicationPersistenceService
                    communicationPersistenceService
    ) {
        this.csvParser = new CSVParser();
        this.dataValidator = new DataValidator();
        this.persistenceService = persistenceService;
        this.communicationPersistenceService =
                communicationPersistenceService;
    }

    public ImportResult importDataset(Path filePath) throws IOException {

        if (filePath == null) {
            throw new IOException("Dataset path cannot be null.");
        }

        long startTime = System.currentTimeMillis();

        long[] totalRecords = {0};
        long[] validRecords = {0};
        long[] invalidRecords = {0};
        long[] persistedObservations = {0};
        long[] persistedCommunications = {0};

        boolean[] headersValidated = {false};

        NetworkWindowAggregator aggregator =
                new NetworkWindowAggregator();

        List<NetworkWindowAggregator.WindowObservation>
                persistenceBuffer =
                new ArrayList<>(PERSISTENCE_BATCH_SIZE);

        List<NetworkFlowRecord> communicationBuffer =
                new ArrayList<>(PERSISTENCE_BATCH_SIZE);

        String sourceDataset =
                "ToN-IoT:" + filePath.getFileName();

        System.out.println("\n======================================");
        System.out.println("       MATRIX-IoT DATASET IMPORT");
        System.out.println("======================================");
        System.out.println("Dataset: " + filePath.toAbsolutePath());
        System.out.println("Window size: 60 seconds");
        System.out.println("Persistence batch size: "
                + PERSISTENCE_BATCH_SIZE);

        csvParser.readInBatches(
                filePath,
                (headers, records) -> {

                    if (!headersValidated[0]) {

                        dataValidator.validateHeaders(headers);

                        // Remove only previous flow records from this
                        // dataset before beginning a fresh import.
                        communicationPersistenceService
                                .clearDatasetCommunications(sourceDataset);

                        headersValidated[0] = true;

                        System.out.println(
                                "CSV header validation successful."
                        );
                    }

                    for (CSVRecord record : records) {

                        totalRecords[0]++;

                        if (!dataValidator.isValidRecord(record)) {
                            invalidRecords[0]++;
                            continue;
                        }

                        try {

                            // Existing mathematical observation pipeline.
                            List<NetworkWindowAggregator.WindowObservation>
                                    completedWindows =
                                    aggregator.add(record);

                            persistenceBuffer.addAll(completedWindows);

                            persistFullObservationBatches(
                                    persistenceBuffer,
                                    sourceDataset,
                                    persistedObservations
                            );

                            // Actual directed communication from CSV.
                            communicationBuffer.add(
                                    toNetworkFlowRecord(record)
                            );

                            validRecords[0]++;

                            persistFullCommunicationBatches(
                                    communicationBuffer,
                                    sourceDataset,
                                    persistedCommunications
                            );

                        } catch (IllegalArgumentException
                                | ArithmeticException exception) {

                            throw new IOException(
                                    "Dataset processing stopped at CSV "
                                    + "record " + totalRecords[0]
                                    + ": " + exception.getMessage(),
                                    exception
                            );
                        }
                    }
                }
        );

        if (!headersValidated[0]) {
            throw new IOException(
                    "Dataset is empty or does not contain a valid header."
            );
        }

        // Finish remaining observation windows.
        persistenceBuffer.addAll(aggregator.finish());

        persistRemainingObservations(
                persistenceBuffer,
                sourceDataset,
                persistedObservations
        );

        // Persist the final communication batch.
        persistCommunicationBatch(
                communicationBuffer,
                sourceDataset,
                persistedCommunications
        );

        long elapsedMillis =
                System.currentTimeMillis() - startTime;

        ImportResult result = new ImportResult(
                filePath.toAbsolutePath(),
                totalRecords[0],
                validRecords[0],
                invalidRecords[0],
                persistedObservations[0],
                elapsedMillis
        );

        printSummary(result, persistedCommunications[0]);

        return result;
    }

    private NetworkFlowRecord toNetworkFlowRecord(
            CSVRecord record
    ) {

        double timestampSeconds =
                Double.parseDouble(record.get("ts").trim());

        if (!Double.isFinite(timestampSeconds)
                || timestampSeconds < 0
                || timestampSeconds > Long.MAX_VALUE / 1000.0) {
            throw new IllegalArgumentException(
                    "Invalid timestamp: " + record.get("ts")
            );
        }

        Instant timestamp = Instant.ofEpochMilli(
                Math.round(timestampSeconds * 1000.0)
        );

        int sourcePort = parsePort(record.get("src_port"));
        int destinationPort = parsePort(record.get("dst_port"));

        long sourcePackets = parseLongValue(
                record.get("src_pkts"), "src_pkts"
        );

        long destinationPackets = parseLongValue(
                record.get("dst_pkts"), "dst_pkts"
        );

        long sourceBytes = parseLongValue(
                record.get("src_bytes"), "src_bytes"
        );

        long destinationBytes = parseLongValue(
                record.get("dst_bytes"), "dst_bytes"
        );

        return new NetworkFlowRecord(
                timestamp,
                record.get("src_ip").trim(),
                record.get("dst_ip").trim(),
                record.get("proto").trim().toLowerCase(),
                sourcePort,
                destinationPort,
                Math.addExact(sourcePackets, destinationPackets),
                Math.addExact(sourceBytes, destinationBytes)
        );
    }

    private int parsePort(String value) {

        if (value == null || value.isBlank() || "-".equals(value.trim())) {
            return 0;
        }

        int port = Integer.parseInt(value.trim());

        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException(
                    "Invalid network port: " + value
            );
        }

        return port;
    }

    private long parseLongValue(String value, String field) {

        double number = Double.parseDouble(value.trim());

        if (!Double.isFinite(number)
                || number < 0
                || number > Long.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "Invalid numeric value for " + field
            );
        }

        return Math.round(number);
    }

    private void persistFullObservationBatches(
            List<NetworkWindowAggregator.WindowObservation> buffer,
            String sourceDataset,
            long[] persistedCount
    ) {

        while (buffer.size() >= PERSISTENCE_BATCH_SIZE) {

            List<NetworkWindowAggregator.WindowObservation> batch =
                    new ArrayList<>(
                            buffer.subList(0, PERSISTENCE_BATCH_SIZE)
                    );

            persistedCount[0] += persistenceService.saveObservations(
                    batch,
                    sourceDataset
            );

            buffer.subList(0, PERSISTENCE_BATCH_SIZE).clear();
        }
    }

    private void persistRemainingObservations(
            List<NetworkWindowAggregator.WindowObservation> buffer,
            String sourceDataset,
            long[] persistedCount
    ) {

        for (int offset = 0; offset < buffer.size();
                offset += PERSISTENCE_BATCH_SIZE) {

            int end = Math.min(
                    offset + PERSISTENCE_BATCH_SIZE,
                    buffer.size()
            );

            List<NetworkWindowAggregator.WindowObservation> batch =
                    new ArrayList<>(buffer.subList(offset, end));

            persistedCount[0] += persistenceService.saveObservations(
                    batch,
                    sourceDataset
            );
        }

        buffer.clear();
    }

    private void persistFullCommunicationBatches(
            List<NetworkFlowRecord> buffer,
            String sourceDataset,
            long[] persistedCount
    ) {

        while (buffer.size() >= PERSISTENCE_BATCH_SIZE) {

            List<NetworkFlowRecord> batch =
                    new ArrayList<>(
                            buffer.subList(0, PERSISTENCE_BATCH_SIZE)
                    );

            persistedCount[0] +=
                    communicationPersistenceService.saveCommunications(
                            batch,
                            sourceDataset
                    );

            buffer.subList(0, PERSISTENCE_BATCH_SIZE).clear();
        }
    }

    private void persistCommunicationBatch(
            List<NetworkFlowRecord> buffer,
            String sourceDataset,
            long[] persistedCount
    ) {

        if (buffer.isEmpty()) {
            return;
        }

        persistedCount[0] +=
                communicationPersistenceService.saveCommunications(
                        new ArrayList<>(buffer),
                        sourceDataset
                );

        buffer.clear();
    }

    private void printSummary(
            ImportResult result,
            long persistedCommunications
    ) {

        System.out.println("\n======================================");
        System.out.println("         IMPORT SUMMARY");
        System.out.println("======================================");

        System.out.println(
                "Total CSV records        : " + result.totalRecords()
        );

        System.out.println(
                "Valid records            : " + result.validRecords()
        );

        System.out.println(
                "Invalid records          : " + result.invalidRecords()
        );

        System.out.println(
                "Saved observations       : "
                        + result.persistedObservations()
        );

        System.out.println(
                "Communication groups     : " + persistedCommunications
        );

        System.out.println(
                "Processing time          : "
                        + result.elapsedMillis() + " ms"
        );

        System.out.println("======================================");
        System.out.println("Dataset ingestion completed.");
    }
}
