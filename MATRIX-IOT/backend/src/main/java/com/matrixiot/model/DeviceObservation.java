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
@Table(name = "device_observations")
public class DeviceObservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    @Column(name = "window_start", nullable = false)
    private Instant windowStart;

    @Column(name = "window_end", nullable = false)
    private Instant windowEnd;

    @Column(name = "packet_rate")
    private Double packetRate;

    @Column(name = "average_packet_size")
    private Double averagePacketSize;

    @Column(name = "flow_duration")
    private Double flowDuration;

    @Column(name = "inter_arrival_time")
    private Double interArrivalTime;

    @Column(name = "failed_connection_ratio")
    private Double failedConnectionRatio;

    @Column(name = "destination_count")
    private Integer destinationCount;

    @Column(name = "destination_entropy")
    private Double destinationEntropy;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "protocol_distribution", columnDefinition = "jsonb")
    private Map<String, Object> protocolDistribution = new HashMap<>();

    @Column(name = "bytes_sent")
    private Long bytesSent;

    @Column(name = "bytes_received")
    private Long bytesReceived;

    @Column(name = "communication_frequency")
    private Double communicationFrequency;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extracted_features",
            nullable = false,
            columnDefinition = "jsonb")
    private Map<String, Object> extractedFeatures = new HashMap<>();

    @Column(name = "attack_label", length = 100)
    private String attackLabel;

    @Column(name = "source_dataset", length = 100)
    private String sourceDataset;

    @Column(name = "created_at",
            insertable = false,
            updatable = false)
    private Instant createdAt;

    public DeviceObservation() {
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

    public Instant getWindowStart() {
        return windowStart;
    }

    public void setWindowStart(Instant windowStart) {
        this.windowStart = windowStart;
    }

    public Instant getWindowEnd() {
        return windowEnd;
    }

    public void setWindowEnd(Instant windowEnd) {
        this.windowEnd = windowEnd;
    }

    public Double getPacketRate() {
        return packetRate;
    }

    public void setPacketRate(Double packetRate) {
        this.packetRate = packetRate;
    }

    public Double getAveragePacketSize() {
        return averagePacketSize;
    }

    public void setAveragePacketSize(Double averagePacketSize) {
        this.averagePacketSize = averagePacketSize;
    }

    public Double getFlowDuration() {
        return flowDuration;
    }

    public void setFlowDuration(Double flowDuration) {
        this.flowDuration = flowDuration;
    }

    public Double getInterArrivalTime() {
        return interArrivalTime;
    }

    public void setInterArrivalTime(Double interArrivalTime) {
        this.interArrivalTime = interArrivalTime;
    }

    public Double getFailedConnectionRatio() {
        return failedConnectionRatio;
    }

    public void setFailedConnectionRatio(Double failedConnectionRatio) {
        this.failedConnectionRatio = failedConnectionRatio;
    }

    public Integer getDestinationCount() {
        return destinationCount;
    }

    public void setDestinationCount(Integer destinationCount) {
        this.destinationCount = destinationCount;
    }

    public Double getDestinationEntropy() {
        return destinationEntropy;
    }

    public void setDestinationEntropy(Double destinationEntropy) {
        this.destinationEntropy = destinationEntropy;
    }

    public Map<String, Object> getProtocolDistribution() {
        return protocolDistribution;
    }

    public void setProtocolDistribution(
            Map<String, Object> protocolDistribution) {
        this.protocolDistribution = protocolDistribution;
    }

    public Long getBytesSent() {
        return bytesSent;
    }

    public void setBytesSent(Long bytesSent) {
        this.bytesSent = bytesSent;
    }

    public Long getBytesReceived() {
        return bytesReceived;
    }

    public void setBytesReceived(Long bytesReceived) {
        this.bytesReceived = bytesReceived;
    }

    public Double getCommunicationFrequency() {
        return communicationFrequency;
    }

    public void setCommunicationFrequency(Double communicationFrequency) {
        this.communicationFrequency = communicationFrequency;
    }

    public Map<String, Object> getExtractedFeatures() {
        return extractedFeatures;
    }

    public void setExtractedFeatures(
            Map<String, Object> extractedFeatures) {
        this.extractedFeatures = extractedFeatures;
    }

    public String getAttackLabel() {
        return attackLabel;
    }

    public void setAttackLabel(String attackLabel) {
        this.attackLabel = attackLabel;
    }

    public String getSourceDataset() {
        return sourceDataset;
    }

    public void setSourceDataset(String sourceDataset) {
        this.sourceDataset = sourceDataset;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
