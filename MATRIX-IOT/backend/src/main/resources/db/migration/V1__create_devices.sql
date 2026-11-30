-- Database migration will be implemented during database setup.

-- =========================================================
-- MATRIX-IoT
-- V1: Core Database Schema
-- =========================================================

-- 1. IoT DEVICES
CREATE TABLE devices (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    external_device_id VARCHAR(150) NOT NULL UNIQUE,
    device_name VARCHAR(200),
    device_type VARCHAR(100),
    manufacturer VARCHAR(150),
    ip_address VARCHAR(45),
    mac_address VARCHAR(50),
    network_zone VARCHAR(100),
    status VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN',
    first_seen TIMESTAMPTZ,
    last_seen TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. DEVICE OBSERVATIONS
CREATE TABLE device_observations (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    device_id BIGINT NOT NULL REFERENCES devices(id),
    window_start TIMESTAMPTZ NOT NULL,
    window_end TIMESTAMPTZ NOT NULL,
    packet_rate DOUBLE PRECISION,
    average_packet_size DOUBLE PRECISION,
    flow_duration DOUBLE PRECISION,
    inter_arrival_time DOUBLE PRECISION,
    failed_connection_ratio DOUBLE PRECISION,
    destination_count INTEGER,
    destination_entropy DOUBLE PRECISION,
    protocol_distribution JSONB,
    bytes_sent BIGINT,
    bytes_received BIGINT,
    communication_frequency DOUBLE PRECISION,
    extracted_features JSONB NOT NULL DEFAULT '{}'::jsonb,
    attack_label VARCHAR(100),
    source_dataset VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_observation_window
        CHECK (window_end >= window_start),
    CONSTRAINT chk_failed_ratio
        CHECK (
            failed_connection_ratio IS NULL
            OR failed_connection_ratio BETWEEN 0 AND 1
        )
);

-- 3. NETWORK COMMUNICATION EDGES
CREATE TABLE network_edges (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_device_id BIGINT NOT NULL REFERENCES devices(id),
    target_device_id BIGINT NOT NULL REFERENCES devices(id),
    observed_at TIMESTAMPTZ NOT NULL,
    packet_count BIGINT DEFAULT 0,
    byte_count BIGINT DEFAULT 0,
    communication_frequency DOUBLE PRECISION,
    edge_weight DOUBLE PRECISION,
    protocol VARCHAR(50),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_different_devices
        CHECK (source_device_id <> target_device_id),
    CONSTRAINT chk_edge_weight
        CHECK (
            edge_weight IS NULL
            OR edge_weight BETWEEN 0 AND 1
        )
);

-- 4. MATHEMATICAL MODEL VERSIONS
CREATE TABLE model_versions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    configuration JSONB NOT NULL DEFAULT '{}'::jsonb,
    training_dataset VARCHAR(150),
    model_status VARCHAR(30) NOT NULL DEFAULT 'DEVELOPMENT',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 5. TRUST ASSESSMENTS
CREATE TABLE trust_assessments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    device_id BIGINT NOT NULL REFERENCES devices(id),
    model_version_id BIGINT REFERENCES model_versions(id),
    assessed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    trust_score DOUBLE PRECISION NOT NULL,
    confidence DOUBLE PRECISION,
    reliability DOUBLE PRECISION,
    anomaly_score DOUBLE PRECISION,
    posterior_normal_probability DOUBLE PRECISION,
    evidence JSONB NOT NULL DEFAULT '{}'::jsonb,
    explanation TEXT,
    CONSTRAINT chk_trust_score
        CHECK (trust_score BETWEEN 0 AND 100),
    CONSTRAINT chk_confidence
        CHECK (confidence IS NULL OR confidence BETWEEN 0 AND 1),
    CONSTRAINT chk_reliability
        CHECK (reliability IS NULL OR reliability BETWEEN 0 AND 1),
    CONSTRAINT chk_posterior
        CHECK (
            posterior_normal_probability IS NULL
            OR posterior_normal_probability BETWEEN 0 AND 1
        )
);

-- 6. NETWORK EXPOSURE RISK ASSESSMENTS
CREATE TABLE risk_assessments (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    device_id BIGINT NOT NULL REFERENCES devices(id),
    assessed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    exposure_score DOUBLE PRECISION NOT NULL,
    direct_exposure DOUBLE PRECISION,
    multi_hop_exposure DOUBLE PRECISION,
    analysis_depth INTEGER DEFAULT 1,
    contributing_devices JSONB NOT NULL DEFAULT '[]'::jsonb,
    explanation TEXT,
    CONSTRAINT chk_exposure_score
        CHECK (exposure_score BETWEEN 0 AND 100)
);

-- 7. SECURITY EVENTS
CREATE TABLE security_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    device_id BIGINT REFERENCES devices(id),
    event_type VARCHAR(100) NOT NULL,
    severity VARCHAR(30) NOT NULL,
    description TEXT,
    event_timestamp TIMESTAMPTZ NOT NULL,
    source VARCHAR(100),
    evidence JSONB NOT NULL DEFAULT '{}'::jsonb,
    acknowledged BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 8. EXPERIMENT RUNS
CREATE TABLE experiment_runs (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    experiment_name VARCHAR(200) NOT NULL,
    experiment_type VARCHAR(100),
    model_version_id BIGINT REFERENCES model_versions(id),
    dataset_name VARCHAR(150),
    configuration JSONB NOT NULL DEFAULT '{}'::jsonb,
    random_seed BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'CREATED',
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 9. EVALUATION METRICS
CREATE TABLE evaluation_metrics (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    experiment_run_id BIGINT NOT NULL REFERENCES experiment_runs(id),
    model_name VARCHAR(150) NOT NULL,
    metric_name VARCHAR(100) NOT NULL,
    metric_value DOUBLE PRECISION NOT NULL,
    evaluation_split VARCHAR(30),
    calculated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- =========================================================
-- INDEXES FOR QUERY PERFORMANCE
-- =========================================================

CREATE INDEX idx_observations_device_time
    ON device_observations(device_id, window_start);

CREATE INDEX idx_observations_dataset
    ON device_observations(source_dataset);

CREATE INDEX idx_edges_source_time
    ON network_edges(source_device_id, observed_at);

CREATE INDEX idx_edges_target_time
    ON network_edges(target_device_id, observed_at);

CREATE INDEX idx_trust_device_time
    ON trust_assessments(device_id, assessed_at);

CREATE INDEX idx_risk_device_time
    ON risk_assessments(device_id, assessed_at);

CREATE INDEX idx_events_device_time
    ON security_events(device_id, event_timestamp);

CREATE INDEX idx_events_severity
    ON security_events(severity);

CREATE INDEX idx_metrics_experiment
    ON evaluation_metrics(experiment_run_id);
