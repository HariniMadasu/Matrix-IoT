# MATRIX-IoT 🌐
### Mathematical Trust Engine for IoT Devices

**Mathematical Trust Assessment and Graph-Based Risk Propagation in IoT Networks**

MATRIX-IoT is a cybersecurity research project that develops a mathematical framework for assessing IoT device trustworthiness and network exposure. It combines behavioural indicators, probabilistic reputation, temporal analysis, statistical anomaly detection, and communication-graph modelling to generate device-level trust and risk assessments.

The project addresses a central challenge in IoT security: a device may appear trustworthy when examined individually, while its communication relationships expose it to suspicious or potentially compromised entities. Similarly, legitimate devices may exhibit unusual traffic patterns because of changing workloads.

MATRIX-IoT brings these perspectives together through an explainable, device-oriented assessment workflow.

---

## Table of Contents

- [Overview](#overview)
- [Problem Statement](#problem-statement)
- [Research Gap](#research-gap)
- [Project Objectives](#project-objectives)
- [Key Contributions](#key-contributions)
- [System Architecture](#system-architecture)
- [Mathematical Methodology](#mathematical-methodology)
- [End-to-End Processing Workflow](#end-to-end-processing-workflow)
- [Dataset Description](#dataset-description)
- [Implementation Details](#implementation-details)
- [Technology Stack](#technology-stack)
- [Database Design](#database-design)
- [API Documentation](#api-documentation)
- [Experimental Setup](#experimental-setup)
- [Evaluation Results](#evaluation-results)
- [Testing and Validation](#testing-and-validation)
- [Applications and Impact](#applications-and-impact)
- [Limitations](#limitations)
- [Future Scope](#future-scope)
- [Conclusion](#conclusion)

---

## Overview

The Internet of Things consists of heterogeneous devices with different hardware capabilities, firmware, communication protocols, and security configurations. These devices continuously exchange data and form complex communication networks.

Traditional device-level assessment may overlook the influence of communication partners. A device with apparently normal local behaviour may communicate with an entity exhibiting suspicious activity. At the same time, static anomaly thresholds may incorrectly classify legitimate workload changes as threats.

MATRIX-IoT explores a unified approach to device trust and network exposure by integrating:

| Analytical Component | Role in MATRIX-IoT |
|---|---|
| Bayesian Reliability | Estimates device reliability from accumulated positive and negative evidence |
| Temporal Analysis | Tracks behavioural changes over time |
| Statistical Anomaly Detection | Identifies unusual observations and traffic patterns |
| Information-Theoretic Analysis | Compares behavioural distributions and measures uncertainty |
| Weighted Trust Fusion | Combines multiple behavioural indicators |
| Communication Graph | Represents source-destination relationships |
| Risk Assessment | Estimates device-level risk from trust and network context |
| Risk Propagation | Extends exposure analysis across multiple communication hops |
| Evaluation Engine | Compares the proposed framework with baseline models |

### System Outputs

The framework is designed to produce:

- Device trust estimates
- Device-level risk assessments
- Direct network exposure
- Multi-hop network exposure
- Communication graph information
- Evaluation metrics for model comparison

---

## Problem Statement

IoT security assessment is challenging because device behaviour is dynamic and network relationships are complex.

A device may generate unusual traffic because of a legitimate workload change, while another device may appear normal locally but maintain communication with a suspicious endpoint.

Assessing devices using isolated behavioural indicators can therefore provide an incomplete picture of network security.

MATRIX-IoT investigates how mathematical trust estimation and graph-based communication analysis can be combined to support more contextual IoT security assessment.

The primary problem addressed is:

**How can device-level behavioural evidence and communication-network relationships be integrated into an explainable mathematical framework for estimating IoT device trust and network exposure?**

---

## Research Gap

Many security assessment approaches focus primarily on one of the following:

- Behavioural anomaly detection
- Device reputation estimation
- Communication-network analysis
- Risk scoring and prioritisation

When these perspectives are treated independently, the resulting assessment may not adequately represent the relationship between individual device behaviour and network-level exposure.

MATRIX-IoT brings these perspectives together in a unified workflow.

The framework combines behavioural evidence and probabilistic reputation to estimate device trust, constructs a directed weighted communication graph, and uses bounded aggregation to estimate direct and indirect exposure.

The project does not claim that graph-based fusion is universally superior to simpler methods. Its effectiveness is investigated through comparative evaluation against mathematical baselines.

---

## Project Objectives

1. Develop a mathematical framework for IoT device trust assessment.
2. Estimate device reliability using Bayesian methods.
3. Analyse temporal and statistical behavioural changes.
4. Extract communication-based features from IoT records.
5. Combine behavioural indicators through weighted trust fusion.
6. Construct a directed, weighted communication graph.
7. Estimate individual device risk from trust assessments.
8. Calculate direct and multi-hop network exposure.
9. Implement a modular Java backend supported by Spring Boot.
10. Store observations and assessments using PostgreSQL.
11. Provide REST APIs for dataset processing and risk analysis.
12. Evaluate the framework against fixed-weight, Beta-reputation, and Z-score baselines.

---

## Key Contributions

### 1. Behavioural Trust Assessment

Integrates multiple communication-based indicators to estimate device reliability rather than relying on a single behavioural feature.

### 2. Probabilistic Reputation Modelling

Uses Bayesian reliability estimation to represent device reputation based on accumulated positive and negative evidence.

### 3. Temporal Behaviour Analysis

Applies EWMA smoothing to incorporate recent observations while retaining historical behavioural context.

### 4. Mathematical Trust Fusion

Combines failure-related, packet-related, and behavioural-divergence indicators using predefined weights.

### 5. Graph-Based Network Context

Models communication relationships as a directed weighted graph to represent traffic between network entities.

### 6. Bounded Exposure Assessment

Uses multiplicative aggregation to calculate direct and multi-hop exposure while keeping risk scores within a defined range.

### 7. Modular Research Implementation

Separates ingestion, mathematical processing, graph analysis, risk assessment, persistence, and evaluation into distinct backend components.

---

## System Architecture

MATRIX-IoT follows a modular backend architecture with six major layers.

```text
                 IoT Communication Dataset
                            |
                            v
                    API / Ingestion Layer
                            |
                            v
                  Validation and Processing
                            |
                            v
                   Behavioural Analysis
                            |
                            v
                 Mathematical Trust Engine
              +-----------------------------+
              | Bayesian Reliability         |
              | Temporal Analysis            |
              | Statistical Anomaly Detection|
              | Entropy and JSD Analysis     |
              | Weighted Trust Fusion        |
              +-----------------------------+
                            |
                            v
                   Device Trust Assessment
                            |
                            v
                  Communication Graph Layer
                            |
                            v
                    Graph Risk Analysis
                            |
                            v
                 Direct and Multi-Hop Risk
                            |
                            v
                    Evaluation Engine
                            |
                            v
                    PostgreSQL Storage
                            |
                            v
                     REST API Results
```

### Architectural Layers

| Layer | Responsibility |
|---|---|
| API Layer | Receives requests and exposes dataset, trust, risk, and evaluation operations |
| Service Layer | Coordinates business logic and analytical workflows |
| Mathematical Layer | Performs probabilistic, temporal, statistical, and trust calculations |
| Graph Layer | Constructs communication graphs and calculates exposure |
| Persistence Layer | Stores devices, observations, edges, assessments, and experiment data |
| Evaluation Layer | Executes model comparison and calculates performance metrics |

This separation allows mathematical components to be tested independently and supports future extensions to the ingestion, graph, and evaluation workflows.

---

## Mathematical Methodology

The mathematical foundation of MATRIX-IoT is organised into device trust estimation, behavioural analysis, trust fusion, communication graph construction, and network exposure assessment.

### 1. Bayesian Reliability Estimation

Bayesian reliability modelling is used to estimate device trust from accumulated evidence.

The model maintains two evidence parameters:

- **Positive evidence:** observations supporting reliable behaviour.
- **Negative evidence:** observations indicating failure-related or undesirable behaviour.

A Beta probability distribution represents the uncertainty associated with device reliability.

The project uses a symmetric initial prior with both parameters set to 2. This gives an initial expected reputation of 0.5 before meaningful evidence is accumulated.

As new observations become available, the reliability parameters are updated according to the evidence collected for the device.

This provides several benefits:

- Represents uncertainty in device reputation.
- Supports incremental updates as observations arrive.
- Avoids treating a device as fully trusted or untrusted from a single observation.
- Provides a probabilistic foundation for trust assessment.

The reliability estimate is a model-derived score and should not be interpreted as a guarantee of device security.

### 2. Temporal Behaviour Analysis

Device behaviour may change because of workload variation, communication patterns, or evolving network conditions.

MATRIX-IoT uses an Exponentially Weighted Moving Average (EWMA) to smooth behavioural observations over time.

The implemented smoothing factor is 0.70.

EWMA gives greater importance to recent observations while retaining information from previous observations. This helps the model respond to changes without allowing a single observation to completely replace historical behaviour.

Temporal smoothing is particularly useful when communication patterns fluctuate and individual observations are noisy.

### 3. Behavioural Divergence Analysis

Behavioural divergence is used to compare observed communication patterns with reference or historical distributions.

The project incorporates information-theoretic techniques, including:

**Shannon Entropy**

Used to measure uncertainty and diversity within a behavioural distribution. It helps characterise whether communication behaviour is concentrated around a few categories or distributed across many categories.

**Jensen–Shannon Divergence**

Used to compare two probability distributions and quantify their behavioural difference. It provides a symmetric measure of divergence between observed and reference patterns.

Together, these methods support the analysis of behavioural variation and contribute to the divergence-related trust component.

### 4. Statistical Anomaly Detection

MATRIX-IoT incorporates statistical deviation analysis to identify observations that differ significantly from expected behaviour.

The implemented anomaly analysis includes:

| Technique | Purpose |
|---|---|
| Z-score analysis | Identifies observations far from the reference mean |
| Z-score threshold | 2.5 |
| Packet-rate P95 | Examines high packet-rate behaviour relative to the 95th percentile |
| Entropy-based analysis | Identifies changes in behavioural uncertainty |

These techniques provide indicators for further investigation.

An anomaly does not automatically imply malicious activity. Legitimate workload changes, protocol behaviour, and incomplete observations can also produce unusual measurements.

### 5. Weighted Trust Fusion

The trust engine combines three normalised behavioural components:

- Failure-related indicator
- Packet-related indicator
- Behavioural-divergence indicator

The configured weights are:

| Trust Component | Weight |
|---|---:|
| Failure-related | 0.55 |
| Packet-related | 0.25 |
| Behavioural divergence | 0.20 |
| **Total** | **1.00** |

The failure-related component has the largest contribution, followed by packet behaviour and behavioural divergence.

The fusion stage combines these indicators into a device-level trust assessment.

The resulting trust score is used as an input to the device risk model.

### 6. Device Risk Conversion

The trust assessment is converted into an individual device risk value.

A lower trust score corresponds to a higher estimated individual risk, while a higher trust score corresponds to a lower estimated individual risk.

This conversion allows the graph layer to use device-level risk values when calculating communication-based exposure.

The risk value represents an estimate based on available observations, not a confirmed compromise state.

### 7. Communication Graph Construction

The communication network is modelled as a directed weighted graph.

Each network entity is represented as a vertex, and each observed communication relationship is represented as a directed edge.

The graph preserves communication direction, allowing the analysis to distinguish traffic from a source entity to a destination entity.

Communication records are aggregated by directed source-destination pairs.

The graph layer includes:

- Network graph construction
- Communication aggregation
- Edge-weight normalisation
- Graph metrics
- Exposure calculation

### 8. Communication Edge Weighting

The edge-weighting process combines communication volume information, including:

- Bytes transferred
- Packets observed
- Communication flows

Logarithmic scaling is applied to reduce the influence of very large traffic values.

The raw edge weights are then normalised using the maximum raw edge weight in the graph.

This produces bounded edge weights that represent relative communication intensity and can be used in exposure calculations.

### 9. Direct Network Exposure

Direct exposure considers the immediate communication relationships of a device.

The exposure model combines:

- The communication weight between connected entities
- The individual risk of the connected entity

A bounded multiplicative aggregation method is used to combine the contributions of neighbouring entities.

This approach avoids unbounded accumulation of risk and reduces the marginal effect of repeated contributions.

The resulting score represents the estimated exposure of a device to risk originating from its direct communication relationships.

### 10. Multi-Hop Risk Propagation

Multi-hop propagation extends the analysis beyond immediate communication partners.

The framework examines how risk may contribute to exposure through further connected entities in the communication graph.

The propagation depth is configurable:

| Parameter | Value |
|---|---:|
| Default propagation depth | 2 hops |
| Minimum depth | 0 |
| Maximum depth | 20 |

A depth of zero disables additional propagation, while larger values allow the analysis to consider more distant communication relationships.

The bounded aggregation approach is retained during propagation to keep exposure values within the defined range.

---

## End-to-End Processing Workflow

The processing workflow transforms raw communication observations into device trust and network exposure assessments.

### Stage 1 — Dataset Ingestion

The ingestion layer receives communication records from a dataset file.

The input is checked for file availability and supported structure before records are parsed.

The import workflow produces a summary of the records processed and the validation outcome.

### Stage 2 — Data Validation

The validation stage checks the structure and content of communication records.

Validation includes:

- Required field checks
- Numeric value validation
- Record format checks
- Handling of invalid or incomplete records
- Safe handling of missing input files

This stage helps prevent malformed observations from entering the analytical workflow.

### Stage 3 — Feature Analysis

The system extracts communication-based behavioural information.

The analysed attributes include:

- Source identifiers
- Destination identifiers
- Packet counts
- Byte counts
- Protocol categories
- Communication relationships
- Behavioural observations

These features provide the evidence used by the trust and graph modules.

### Stage 4 — Device Trust Assessment

The trust engine processes behavioural evidence using Bayesian reliability estimation, temporal analysis, statistical anomaly detection, and behavioural-divergence analysis.

The normalised indicators are combined through weighted trust fusion to generate a device-level trust assessment.

### Stage 5 — Communication Graph Generation

The graph builder identifies network entities and constructs directed communication relationships.

Traffic is aggregated for each source-destination pair, and edge weights are calculated and normalised.

The resulting graph represents the observed communication structure of the network.

### Stage 6 — Risk Assessment

The risk service converts device trust into individual risk values and calculates direct exposure from communication relationships.

The exposure calculator supports configurable multi-hop propagation to investigate indirect network exposure.

### Stage 7 — Persistence and Evaluation

The resulting device and risk assessments are stored in PostgreSQL.

The evaluation workflow compares MATRIX-IoT with baseline models and calculates classification and calibration metrics.

Results can be retrieved through the REST API for analysis and reporting.

---

## Dataset Description

The analytical dataset profile contains the following communication records.

| Attribute | Value |
|---|---:|
| Communication records | 870,584 |
| Distinct source identifiers | 96 |
| Distinct destination identifiers | 1,496 |
| Protocol categories | 3 |
| Total packets | 6,581,135 |
| Total bytes | 3,242,883,332 |
| Zero-byte records | 822,959 |
| Non-zero-byte records | 47,625 |

### Traffic Distribution

The dataset contains a high proportion of zero-byte records.

| Record Type | Count | Percentage |
|---|---:|---:|
| Zero-byte records | 822,959 | 94.53% |
| Non-zero-byte records | 47,625 | 5.47% |
| **Total** | **870,584** | **100%** |

Zero-byte records are not automatically considered malicious or invalid. Their interpretation depends on the dataset, protocol semantics, and the meaning of the recorded communication events.

### Dataset Considerations

The dataset profile provides the basis for behavioural and graph analysis.

However, aggregate statistics alone do not establish the quality of ground-truth labels. The dataset source, licence, label definitions, and mapping between observations and evaluation outcomes require documentation and verification.

---

## Implementation Details

MATRIX-IoT is implemented as a modular Java backend using Spring Boot and PostgreSQL.

### Core Analytical Components

| Component | Responsibility |
|---|---|
| `BayesianReliability` | Probabilistic device reliability estimation |
| `TemporalAnalyzer` | EWMA-based temporal behaviour analysis |
| `JensenShannonDivergence` | Behavioural distribution comparison |
| `AnomalyDetector` | Statistical anomaly analysis |
| `NetworkGraphBuilder` | Communication graph construction |
| `CommunicationAnalyzer` | Communication weight aggregation |
| `ExposureCalculator` | Direct and multi-hop exposure calculation |
| `GraphMetrics` | Graph-related analysis |
| `TrustService` | Device trust assessment workflow |
| `RiskService` | Graph-based risk analysis |
| `EvaluationEngine` | Evaluation workflow and metrics |

### Backend Responsibilities

The backend supports:

- Dataset ingestion and validation
- Device-level trust assessment
- Mathematical trust computation
- Directed graph construction
- Communication edge-weight analysis
- Direct exposure calculation
- Multi-hop exposure propagation
- Risk assessment persistence
- Evaluation and baseline comparison

The modular design separates request handling from mathematical calculations and database operations.

---

## Technology Stack

| Category | Technology | Purpose |
|---|---|---|
| Programming Language | Java 21 | Backend implementation and mathematical computation |
| Backend Framework | Spring Boot | REST services and application architecture |
| Build Tool | Maven | Dependency management and project build |
| Database | PostgreSQL 13 | Structured data persistence |
| API Architecture | REST | Communication between clients and backend |
| Version Control | Git | Source-code versioning |
| Repository Hosting | GitHub | Project source and documentation |

### Selected Frontend and Visualisation Stack

| Technology | Purpose |
|---|---|
| React | Component-based user interface |
| TypeScript | Typed frontend development |
| Vite | Frontend development and build tooling |
| Cytoscape.js | Network graph visualisation |
| Apache ECharts | Analytical charts and visualisation |

The frontend technologies represent the selected visualisation stack. Complete frontend and backend integration should only be claimed after implementation and end-to-end testing have been verified.

---

## Database Design

PostgreSQL is used to store device information, communication observations, graph relationships, assessments, and experiment data.

The database design includes the following entities and tables.

| Table / Entity | Purpose |
|---|---|
| `devices` | Stores device identifiers and associated metadata |
| `device_observations` | Stores communication observations and behavioural evidence |
| `network_edges` | Represents communication relationships between entities |
| `risk_assessments` | Stores device-level risk and exposure assessments |
| `experiment_runs` | Records evaluation or experiment execution information |
| `evaluation_metrics` | Stores calculated evaluation metrics |

The persistence layer supports structured storage and retrieval of analytical results.

The database design also provides a foundation for maintaining device-level assessment history and comparing results across experiment runs.

---

## API Documentation

MATRIX-IoT exposes REST endpoints for dataset processing and risk assessment.

### Risk and Dataset APIs

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/datasets/import` | Imports and validates communication records |
| POST | `/api/risks/analyze` | Executes device and network risk analysis |
| GET | `/api/risks` | Retrieves stored risk assessments |
| GET | `/api/risks/devices/{deviceId}` | Retrieves a specific device's risk assessment |

### Risk Analysis Configuration

The risk analysis endpoint supports configurable propagation depth.

| Parameter | Configuration |
|---|---:|
| Default depth | 2 |
| Minimum depth | 0 |
| Maximum depth | 20 |

The API layer forwards requests to the appropriate service, which coordinates mathematical processing, graph analysis, and persistence.

---

## Experimental Setup

The evaluation framework compares MATRIX-IoT with mathematical baseline models to investigate its device-level assessment performance.

### Baseline Models

| Model | Description |
|---|---|
| Fixed-Weight Baseline | Combines selected indicators using predefined weights |
| Beta-Reputation Baseline | Estimates device reputation using positive and negative evidence |
| Z-Score Baseline | Identifies statistical deviations from a reference distribution |
| MATRIX-IoT | Combines behavioural trust assessment with communication-graph exposure |

### Evaluation Metrics

The framework includes classification and probability-calibration metrics.

| Metric | Purpose |
|---|---|
| Accuracy | Measures the overall proportion of correct classifications |
| Precision | Measures the proportion of predicted positive cases that are correct |
| Recall | Measures the proportion of actual positive cases identified |
| F1-score | Represents the balance between precision and recall |
| ROC-AUC | Evaluates ranking performance across classification thresholds |
| PR-AUC | Evaluates precision-recall performance |
| Brier Score | Measures probabilistic prediction error |
| Expected Calibration Error | Measures the difference between predicted confidence and observed accuracy |
| Maximum Calibration Error | Reports the largest calibration gap across confidence bins |

Calibration metrics are included because a model may produce reasonable classification results while its predicted probabilities remain poorly calibrated.

---

## Evaluation Results

### Recorded MATRIX-IoT Classification Performance

| Metric | Result |
|---|---:|
| Accuracy | 83.33% |
| Recall | 78.95% |
| Precision | 55.56% |
| F1-score | 65.22% |

### Interpretation

**Accuracy — 83.33%**

The model correctly classified 83.33% of the evaluated cases under the recorded experimental configuration.

**Recall — 78.95%**

The model identified a substantial proportion of the actual positive cases. This indicates a recall-oriented detection profile in the recorded experiment.

**Precision — 55.56%**

Precision is lower than recall, indicating that false-positive predictions remain an important consideration.

**F1-score — 65.22%**

The F1-score reflects the balance between precision and recall and provides a more informative view than accuracy alone when the positive and negative classes are not equally represented.

### Baseline Comparison

The recorded comparison indicates that the Fixed-Weight baseline achieved higher ROC-AUC and PR-AUC than MATRIX-IoT.

This is an important finding: the current experiment does not establish that graph-based trust fusion provides a ranking-performance advantage over simpler baseline approaches.

The project therefore treats the results as an initial evaluation of the proposed framework rather than a claim of universal superiority.

Numeric ROC-AUC and PR-AUC values, as well as a confusion matrix, are not stated here because they were not provided in the reported results.

---

## Testing and Validation

The backend test suite recorded the following results.

| Test Result | Count |
|---|---:|
| Total automated tests | 71 |
| Passed | 71 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Execution time | 12.892 seconds |

### Functional Test Coverage

The test suite includes checks for:

- Valid dataset file handling
- Missing dataset file handling
- Invalid record handling
- Valid propagation depth
- Negative propagation depth rejection
- Propagation depth above the allowed maximum
- Existing device lookup
- Unknown device lookup
- Graph edge normalisation
- Bounded exposure aggregation
- Evaluation metric calculation
- Calibration metric calculation

### Dataset Import Fixture

The import module was tested using a small fixture containing five records.

| Import Metric | Result |
|---|---:|
| Records processed | 5 |
| Valid records | 5 |
| Invalid records | 0 |
| Validation success rate | 100% |
| Processing time | 263 ms |
| Persisted observations / edges | 0 |

The fixture confirms successful parsing and validation of the five test records.

However, the fixture persisted no observations or edges. Therefore, this test does not demonstrate full-scale dataset persistence or complete end-to-end integration.

---

## Applications and Impact

MATRIX-IoT provides a research foundation for contextual IoT security assessment.

Potential applications include:

- Device trust ranking
- Network exposure prioritisation
- Security investigation support
- Communication graph analysis
- Behavioural anomaly assessment
- IoT gateway monitoring
- Research into mathematical trust models
- Evaluation of device-level and network-level risk approaches

The framework can help researchers and security analysts investigate how individual device behaviour and communication relationships contribute to overall network exposure.

---

## Limitations

MATRIX-IoT is a research prototype. Its current results and implementation should be interpreted within the scope of the available dataset and experimental configuration.

### Dataset Limitations

- The exact dataset source and licence require documentation.
- Ground-truth label semantics require verification.
- Aggregate traffic statistics do not establish label quality.
- Zero-byte records require protocol and dataset context.

### Evaluation Limitations

- Supervised evaluation depends on verified mapping between observations and labels.
- The recorded Fixed-Weight baseline performs better on ROC-AUC and PR-AUC.
- The current results do not establish a ranking advantage for graph-based fusion.
- Independent test sets, cross-validation, and calibration analysis remain important.

### Implementation Limitations

- The five-record import fixture persisted no observations or edges.
- Full-scale persistence requires further verification.
- Complete data-to-metrics integration requires additional testing.
- The detection-delay calculator is not confirmed as connected to the evaluation engine.
- The frontend should not be described as a fully integrated dashboard until implementation and testing are complete.

### Model Limitations

- Trust scores are estimates derived from available evidence.
- A high trust score does not guarantee that a device is secure.
- Exposure accuracy depends on identifier semantics and observation completeness.
- Edge-weighting choices influence the resulting network exposure.
- Large communication graphs may increase computational cost.
- False positives may lead to unnecessary security investigations.

---

## Future Scope

### 1. Verified Evaluation

Strengthen the experimental framework using verified labels, independent test sets, cross-validation, and calibration analysis.

### 2. Model Refinement

Investigate adaptive trust-weight selection and conduct component-wise ablation studies to understand the contribution of individual behavioural and graph features.

### 3. Real-Time Monitoring

Extend offline dataset ingestion towards continuous communication processing and real-time alert prioritisation.

### 4. Advanced Graph Intelligence

Explore temporal graphs, centrality measures, community detection, and graph-based anomaly analysis.

### 5. Explainable Assessment

Provide detailed breakdowns of trust components, communication relationships, and individual exposure contributions to improve analyst interpretability.

### 6. Operational Dashboard

Develop a fully integrated dashboard supporting:

- Device inventory
- Trust overview
- Risk prioritisation
- Communication topology
- Device investigation panels
- Historical behavioural trends

### 7. Privacy-Aware and Edge-Based Analysis

Investigate privacy-aware processing, data minimisation, access control, and lightweight trust computation near IoT gateways.

### 8. Scalability

Improve graph representation and analytical efficiency to support larger IoT networks and more extensive communication datasets.

---

## Conclusion

MATRIX-IoT presents a mathematical and software-based framework for assessing trust and network exposure in Internet of Things environments.

The project addresses the limitations of isolated device assessment by combining behavioural indicators, Bayesian reliability estimation, temporal smoothing, information-theoretic analysis, and weighted trust fusion.

Communication relationships are represented using directed weighted graphs, enabling the calculation of direct and multi-hop exposure through bounded risk aggregation.

The modular Java and Spring Boot backend, supported by PostgreSQL persistence, separates dataset ingestion, device trust assessment, mathematical processing, graph analysis, risk calculation, and evaluation.

The recorded results demonstrate a promising recall-oriented assessment profile while also identifying important areas for further investigation, particularly precision, ranking performance, verified ground-truth labels, and complete data-to-metrics integration.

MATRIX-IoT serves as an extensible research prototype for explainable mathematical trust modelling and network-context-aware IoT security assessment.

---

**MATRIX-IoT — Assessing device trust through behaviour, mathematics, and network context.**
