package com.matrixiot.model;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "trust_assessments")
public class TrustAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    @Column(name = "model_version_id")
    private Long modelVersionId;

    @Column(name = "assessed_at",
            insertable = false,
            updatable = false)
    private Instant assessedAt;

    @Column(name = "trust_score", nullable = false)
    private Double trustScore;

    @Column(name = "confidence")
    private Double confidence;

    @Column(name = "reliability")
    private Double reliability;

    @Column(name = "anomaly_score")
    private Double anomalyScore;

    @Column(name = "posterior_normal_probability")
    private Double posteriorNormalProbability;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "evidence",
            nullable = false,
            columnDefinition = "jsonb")
    private Map<String, Object> evidence = new HashMap<>();

    @Column(name = "explanation")
    private String explanation;

    public TrustAssessment() {
    }

    public Long getId() {
        return id;
    }

    public Device getDevice() {
        return device;
    }

    public void setDevice(Device device) {
        this.device = device;
    }

    public Long getModelVersionId() {
        return modelVersionId;
    }

    public void setModelVersionId(Long modelVersionId) {
        this.modelVersionId = modelVersionId;
    }

    public Instant getAssessedAt() {
        return assessedAt;
    }

    public Double getTrustScore() {
        return trustScore;
    }

    public void setTrustScore(Double trustScore) {
        this.trustScore = trustScore;
    }

    public Double getConfidence() {
        return confidence;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public Double getReliability() {
        return reliability;
    }

    public void setReliability(Double reliability) {
        this.reliability = reliability;
    }

    public Double getAnomalyScore() {
        return anomalyScore;
    }

    public void setAnomalyScore(Double anomalyScore) {
        this.anomalyScore = anomalyScore;
    }

    public Double getPosteriorNormalProbability() {
        return posteriorNormalProbability;
    }

    public void setPosteriorNormalProbability(
            Double posteriorNormalProbability) {
        this.posteriorNormalProbability = posteriorNormalProbability;
    }

    public Map<String, Object> getEvidence() {
        return evidence;
    }

    public void setEvidence(Map<String, Object> evidence) {
        this.evidence = evidence;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }
}