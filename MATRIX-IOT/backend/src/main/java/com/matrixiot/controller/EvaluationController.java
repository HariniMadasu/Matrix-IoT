
package com.matrixiot.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.matrixiot.service.EvaluationService;
import com.matrixiot.service.EvaluationService.EvaluationRunResult;

@RestController
@RequestMapping("/api/evaluations")
public class EvaluationController {

    private final EvaluationService evaluationService;

    public EvaluationController(
            EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @PostMapping("/run")
    public ResponseEntity<EvaluationRunResult> runEvaluation(
            @RequestParam(
                    defaultValue = "ToN-IoT:Network_dataset_1.csv"
            ) String datasetName,

            @RequestParam(defaultValue = "0.5")
            double threshold) {

        return ResponseEntity.ok(
                evaluationService.runEvaluation(
                        datasetName,
                        threshold
                )
        );
    }
}
