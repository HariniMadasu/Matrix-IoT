package com.matrixiot.model;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "risk_assessments")
public class RiskAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false)
    private Long deviceId;

    @Column(name = "assessed_at")
    private Instant assessedAt;

    @Column(name = "exposure_score", nullable = false)
    private Double exposureScore;

    @Column(name = "direct_exposure")
    private Double directExposure;

    @Column(name = "multi_hop_exposure")
    private Double multiHopExposure;

    @Column(name = "analysis_depth")
    private Integer analysisDepth;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "contributing_devices", columnDefinition = "jsonb", nullable = false)
    private String contributingDevices = "[]";

    @Column(name = "explanation", columnDefinition = "TEXT")
    private String explanation;

    @PrePersist
    public void prePersist() {
        if (assessedAt == null) {
            assessedAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Long getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(Long deviceId) {
        this.deviceId = deviceId;
    }

    public Instant getAssessedAt() {
        return assessedAt;
    }

    public void setAssessedAt(Instant assessedAt) {
        this.assessedAt = assessedAt;
    }

    public Double getExposureScore() {
        return exposureScore;
    }

    public void setExposureScore(Double exposureScore) {
        this.exposureScore = exposureScore;
    }

    public Double getDirectExposure() {
        return directExposure;
    }

    public void setDirectExposure(Double directExposure) {
        this.directExposure = directExposure;
    }

    public Double getMultiHopExposure() {
        return multiHopExposure;
    }

    public void setMultiHopExposure(Double multiHopExposure) {
        this.multiHopExposure = multiHopExposure;
    }

    public Integer getAnalysisDepth() {
        return analysisDepth;
    }

    public void setAnalysisDepth(Integer analysisDepth) {
        this.analysisDepth = analysisDepth;
    }

    public String getContributingDevices() {
        return contributingDevices;
    }

    public void setContributingDevices(String contributingDevices) {
        this.contributingDevices = contributingDevices;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }
}