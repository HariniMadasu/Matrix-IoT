
package com.matrixiot.ingestion;

import java.io.IOException;
import java.io.PushbackReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;

public class CSVParser {

    private static final int BATCH_SIZE = 5000;

    public void readInBatches(
            Path filePath,
            BatchProcessor processor
    ) throws IOException {

        if (filePath == null || !Files.isRegularFile(filePath)) {
            throw new IOException(
                    "CSV file does not exist: " + filePath
            );
        }

        if (!Files.isReadable(filePath)) {
            throw new IOException(
                    "CSV file is not readable: " + filePath
            );
        }

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .get();

        long totalRecords = 0;

        try (
                PushbackReader reader = new PushbackReader(
                        Files.newBufferedReader(
                                filePath,
                                StandardCharsets.UTF_8
                        ),
                        1
                )
        ) {

            // Remove UTF-8 BOM if it exists at the beginning.
            int firstCharacter = reader.read();

            if (firstCharacter != 0xFEFF && firstCharacter != -1) {
                reader.unread(firstCharacter);
            }

            try (
                    org.apache.commons.csv.CSVParser parser =
                            format.parse(reader)
            ) {

                Map<String, Integer> headers = parser.getHeaderMap();

                if (headers == null || headers.isEmpty()) {
                    throw new IOException(
                            "CSV file does not contain valid headers."
                    );
                }

                System.out.println(
                        "CSV headers successfully detected: "
                                + headers.size()
                );

                List<CSVRecord> batch =
                        new ArrayList<>(BATCH_SIZE);

                for (CSVRecord record : parser) {

                    batch.add(record);
                    totalRecords++;

                    if (batch.size() >= BATCH_SIZE) {

                        processor.process(headers, batch);

                        batch.clear();
                    }
                }

                // Process the remaining records.
                if (!batch.isEmpty()) {
                    processor.process(headers, batch);
                }
            }
        }

        System.out.println(
                "Total CSV records read: " + totalRecords
        );
    }

    @FunctionalInterface
    public interface BatchProcessor {

        void process(
                Map<String, Integer> headers,
                List<CSVRecord> records
        ) throws IOException;
    }
}
