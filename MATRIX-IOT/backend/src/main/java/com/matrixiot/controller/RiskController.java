
package com.matrixiot.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.matrixiot.dto.RiskDTO;
import com.matrixiot.model.RiskAssessment;
import com.matrixiot.service.RiskService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/risks")
public class RiskController {

    private final RiskService riskService;

    public RiskController(RiskService riskService) {
        this.riskService = riskService;
    }

    @PostMapping("/analyze")
    public ResponseEntity<List<RiskDTO>> analyzeNetwork(
            @RequestParam(defaultValue = "2")
            @Min(0) @Max(20) int propagationSteps) {

        return ResponseEntity.ok(
                riskService.analyzeNetwork(propagationSteps)
        );
    }

    @GetMapping("/devices/{deviceId}")
    public ResponseEntity<List<RiskAssessment>> getDeviceRiskHistory(
            @PathVariable Long deviceId) {

        return ResponseEntity.ok(
                riskService.getDeviceRiskHistory(deviceId)
        );
    }

    @GetMapping
    public ResponseEntity<List<RiskAssessment>> getAllRiskAssessments() {

        return ResponseEntity.ok(
                riskService.getAllRiskAssessments()
        );
    }
}
