
package com.matrixiot.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.matrixiot.ingestion.DatasetAuditResult;
import com.matrixiot.ingestion.DatasetImportRequest;
import com.matrixiot.ingestion.DatasetImporter;
import com.matrixiot.ingestion.DatasetQualityAuditor;
import com.matrixiot.ingestion.ImportResult;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/datasets")
public class DatasetController {

    private final DatasetImporter datasetImporter;
    private final DatasetQualityAuditor qualityAuditor;

    public DatasetController(
            DatasetImporter datasetImporter,
            DatasetQualityAuditor qualityAuditor
    ) {
        this.datasetImporter = datasetImporter;
        this.qualityAuditor = qualityAuditor;
    }

    @PostMapping("/import")
    public ResponseEntity<ImportResult> importDataset(
            @Valid @RequestBody DatasetImportRequest request
    ) {
        try {
            Path datasetPath = resolveDatasetPath(request);

            ImportResult result =
                    datasetImporter.importDataset(datasetPath);

            return ResponseEntity.ok(result);

        } catch (ResponseStatusException exception) {
            throw exception;

        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Dataset import failed: " + exception.getMessage(),
                    exception
            );
        }
    }

    @PostMapping("/audit")
    public ResponseEntity<DatasetAuditResult> auditDataset(
            @Valid @RequestBody DatasetImportRequest request
    ) {
        try {
            Path datasetPath = resolveDatasetPath(request);

            DatasetAuditResult result =
                    qualityAuditor.audit(datasetPath);

            return ResponseEntity.ok(result);

        } catch (ResponseStatusException exception) {
            throw exception;

        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Dataset audit failed: " + exception.getMessage(),
                    exception
            );
        }
    }

    private Path resolveDatasetPath(
            DatasetImportRequest request
    ) throws IOException {

        Path allowedRoot = Path.of(
                "..", "datasets", "raw"
        ).toRealPath();

        Path datasetPath = Path.of(
                request.datasetPath()
        ).toRealPath();

        if (!datasetPath.startsWith(allowedRoot)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Dataset must be inside datasets/raw."
            );
        }

        if (!Files.isRegularFile(datasetPath)
                || !Files.isReadable(datasetPath)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Dataset must be a readable regular file."
            );
        }

        return datasetPath;
    }
}
