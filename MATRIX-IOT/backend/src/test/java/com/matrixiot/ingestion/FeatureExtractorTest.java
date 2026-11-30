
package com.matrixiot.ingestion;

import java.io.StringReader;
import java.util.Map;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

class FeatureExtractorTest {

    private final FeatureExtractor extractor = new FeatureExtractor();

    private CSVRecord createRecord(String row) throws Exception {

        String csv = """
                ts,src_ip,dst_ip,src_port,dst_port,proto,conn_state,src_bytes,dst_bytes,src_pkts,dst_pkts,duration,label,type
                """ + row;

        try (org.apache.commons.csv.CSVParser parser =
                org.apache.commons.csv.CSVParser.parse(
                        new StringReader(csv),
                        CSVFormat.DEFAULT.builder()
                                .setHeader()
                                .setSkipHeaderRecord(true)
                                .build()
                )) {
            return parser.getRecords().get(0);
        }
    }

    @Test
    void shouldCalculateFeatures() throws Exception {

        CSVRecord record = createRecord(
                "1700000000,192.168.1.10,192.168.1.20,50001,80,tcp,SF,1200,2400,10,20,2,0,normal"
        );

        Map<String, Double> features =
                extractor.extractFeatures(record);

        assertEquals(3600.0, features.get("total_bytes"), 0.000001);
        assertEquals(30.0, features.get("total_packets"), 0.000001);
        assertEquals(15.0, features.get("packet_rate"), 0.000001);
        assertEquals(1800.0, features.get("byte_rate"), 0.000001);
        assertEquals(2.0, features.get("connection_duration"), 0.000001);

        assertEquals(
            10.0 / 30.0,
            features.get("source_packet_proportion"),
            0.000001
        );
    }

    @Test
    void shouldHandleZeroPackets() throws Exception {

        CSVRecord record = createRecord(
                "1700000000,192.168.1.10,192.168.1.20,50001,80,tcp,SF,0,0,0,0,2,0,normal"
        );

        Map<String, Double> features =
                extractor.extractFeatures(record);

        assertEquals(0.0, features.get("average_packet_size"), 0.000001);
        assertEquals(0.0, features.get("packet_rate"), 0.000001);       
    }

    @Test
    void shouldRejectMissingNumericValue() throws Exception {

        CSVRecord record = createRecord(
                "1700000000,192.168.1.10,192.168.1.20,50001,80,tcp,SF,,2400,10,20,2,0,normal"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> extractor.extractFeatures(record)
        );
    }

    @Test
    void shouldRejectNegativeNumericValue() throws Exception {

        CSVRecord record = createRecord(
                "1700000000,192.168.1.10,192.168.1.20,50001,80,tcp,SF,-100,2400,10,20,2,0,normal"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> extractor.extractFeatures(record)
        );
    }
}
