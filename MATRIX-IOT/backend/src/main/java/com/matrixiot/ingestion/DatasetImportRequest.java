
package com.matrixiot.ingestion;

import jakarta.validation.constraints.NotBlank;

public record DatasetImportRequest(

        @NotBlank(message = "Dataset path is required")
        String datasetPath

) {
}
