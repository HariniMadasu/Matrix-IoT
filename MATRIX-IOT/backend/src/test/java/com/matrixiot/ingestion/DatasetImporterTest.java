
package com.matrixiot.ingestion;

import java.net.URISyntaxException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.matrixiot.service.NetworkCommunicationPersistenceService;
import com.matrixiot.service.ObservationPersistenceService;

class DatasetImporterTest {

    @Test
    void shouldImportSmallNetworkDataset() throws Exception {

        Path datasetPath = getTestDatasetPath();

        ObservationPersistenceService persistenceService =
                mock(ObservationPersistenceService.class);

        NetworkCommunicationPersistenceService communicationService =
                mock(NetworkCommunicationPersistenceService.class);

        DatasetImporter importer =
                new DatasetImporter(
                        persistenceService,
                        communicationService
                );

        ImportResult result =
                importer.importDataset(datasetPath);

        assertNotNull(result);

        verify(persistenceService, atLeastOnce())
                .saveObservations(
                        anyCollection(),
                        anyString()
                );

        verify(communicationService, atLeastOnce())
                .saveCommunications(
                        anyCollection(),
                        anyString()
                );
    }

    private Path getTestDatasetPath()
            throws URISyntaxException {

        return Path.of(
                getClass()
                        .getClassLoader()
                        .getResource("sample-network.csv")
                        .toURI()
        );
    }
}
