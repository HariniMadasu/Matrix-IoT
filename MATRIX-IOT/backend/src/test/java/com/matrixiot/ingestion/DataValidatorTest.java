
package com.matrixiot.ingestion;

import java.io.StringReader;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class DataValidatorTest {

    private final DataValidator validator = new DataValidator();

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

    private String validRow() {
        return "1700000000,192.168.1.10,192.168.1.20,50001,80,tcp,SF,1200,2400,10,12,2.5,0,normal";
    }

    @Test
    void shouldAcceptValidRecord() throws Exception {
        assertTrue(validator.isValidRecord(createRecord(validRow())));
    }

    @Test
    void shouldRejectMissingSourceIp() throws Exception {
        String row = ",192.168.1.20,50001,80,tcp,SF,1200,2400,10,12,2.5,0,normal";
        assertFalse(validator.isValidRecord(createRecord(row)));
    }

    @Test
    void shouldRejectNegativeBytes() throws Exception {
        String row = validRow().replace(",1200,", ",-1200,");
        assertFalse(validator.isValidRecord(createRecord(row)));
    }

    @Test
    void shouldRejectInvalidTimestamp() throws Exception {
        String row = validRow().replace("1700000000", "invalid-time");
        assertFalse(validator.isValidRecord(createRecord(row)));
    }

    @Test
    void shouldRejectInvalidPort() throws Exception {
        String row = validRow().replace(",50001,80,", ",70000,80,");
        assertFalse(validator.isValidRecord(createRecord(row)));
    }

    @Test
    void shouldRejectInvalidLabel() throws Exception {
        String row = validRow().replace(",0,normal", ",5,normal");
        assertFalse(validator.isValidRecord(createRecord(row)));
    }

    @Test
    void shouldProvideValidationReason() throws Exception {
        String row = validRow().replace(",1200,", ",-1200,");
        DataValidator.ValidationResult result =
                validator.validateRecord(createRecord(row));

        assertFalse(result.valid());
        assertNotEquals("Valid", result.reason());
    }
}
