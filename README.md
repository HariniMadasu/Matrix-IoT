# MATRIX-IoT 🌐
### Mathematical Trust Engine for IoT Devices

**An explainable mathematical framework for IoT device trust assessment and network exposure analysis.**

MATRIX-IoT is a cybersecurity research project that combines probabilistic reputation, statistical behavioural analysis, temporal smoothing, and graph-based risk assessment to study the trustworthiness of interconnected IoT devices.

Unlike approaches that examine devices only in isolation, MATRIX-IoT considers both **individual device behaviour** and **communication-network relationships**. This enables the system to estimate device-level trust and investigate how exposure may extend through connected entities.

---

## Table of Contents

- [Overview](#overview)
- [Problem Statement](#problem-statement)
- [Objectives](#objectives)
- [System Architecture](#system-architecture)
- [Mathematical Methodology](#mathematical-methodology)
- [Step-by-Step Processing Pipeline](#step-by-step-processing-pipeline)
- [Dataset Profile](#dataset-profile)
- [Technology Stack](#technology-stack)
- [Evaluation and Results](#evaluation-and-results)
- [Testing and Validation](#testing-and-validation)
- [Limitations](#limitations)
- [Future Scope](#future-scope)

---

## Overview

IoT environments contain heterogeneous devices that continuously exchange information through communication networks. A device may exhibit normal behaviour individually while being connected to suspicious or potentially compromised entities.

MATRIX-IoT addresses this challenge through a mathematical trust engine that integrates:

| Component | Purpose |
|---|---|
| Behavioural Analysis | Extracts communication-based evidence |
| Bayesian Reputation | Represents device reliability probabilistically |
| Temporal Smoothing | Incorporates historical and recent observations |
| Statistical Analysis | Identifies behavioural deviations |
| Information Theory | Measures behavioural uncertainty and divergence |
| Graph Theory | Models communication relationships |
| Risk Propagation | Estimates direct and indirect network exposure |

The system is designed to support **explainable security assessment and device risk prioritisation**, rather than claiming to provide automatic prevention or definitive compromise detection.

---

## Problem Statement

Existing IoT security approaches often analyse behavioural anomalies, device reputation, and network relationships separately.

This creates several challenges:

- Individual device assessment may ignore communication partners.
- Static thresholds may not represent changing device behaviour.
- Single observations may not reflect long-term reliability.
- Network relationships may expose otherwise normal devices to indirect risk.
- Trust models require objective evaluation against baseline approaches.

MATRIX-IoT proposes a unified mathematical framework that combines behavioural evidence with communication-network context to estimate device trust and exposure.

---

## Objectives

1. Import and validate IoT communication records.
2. Identify source and destination entities.
3. Extract communication-based behavioural indicators.
4. Estimate device reputation using probabilistic modelling.
5. Incorporate temporal behaviour through EWMA.
6. Combine behavioural signals using weighted fusion.
7. Construct a weighted directed communication graph.
8. Calculate bounded device exposure.
9. Support configurable multi-hop risk propagation.
10. Store assessments and expose results through REST APIs.
11. Compare the proposed approach with mathematical baselines.

---

## System Architecture

```text
          IoT Communication Dataset
                     |
                     v
             Dataset Ingestion
                     |
                     v
          Validation & Preprocessing
                     |
                     v
           Behavioural Indicators
                     |
                     v
          Mathematical Trust Engine
          ┌────────────────────────┐
          │ Bayesian Reputation    │
          │ EWMA Temporal Smoothing│
          │ Statistical Deviation  │
          │ Entropy & JSD Analysis │
          │ Weighted Trust Fusion  │
          └────────────────────────┘
                     |
                     v
            Device-Level Assessment
                     |
                     v
          Communication Graph Builder
                     |
                     v
             Edge Weight Analysis
                     |
                     v
            Direct Exposure Analysis
                     |
                     v
           Multi-Hop Risk Propagation
                     |
                     v
            Risk Assessment Storage
                     |
                     v
             Evaluation & APIs
```

The backend follows a modular design that separates ingestion, mathematical processing, graph construction, risk assessment, persistence, and evaluation.

---

## Mathematical Methodology

The mathematical model combines probabilistic reputation, temporal smoothing, statistical deviation, information-theoretic analysis, weighted graph construction, and bounded risk aggregation.

### 1. Bayesian Reputation Estimation

A Beta distribution is used to represent uncertainty in device reliability.

Let:

- \(\alpha\) represent accumulated positive evidence.
- \(\beta\) represent accumulated negative evidence.

The probability density function is:

\[
f(x;\alpha,\beta)=
\frac{x^{\alpha-1}(1-x)^{\beta-1}}
{B(\alpha,\beta)}
\]

where \(B(\alpha,\beta)\) is the Beta function.

The expected reputation is:

\[
\mathbb{E}[X]=\frac{\alpha}{\alpha+\beta}
\]

For an initially unobserved device, the symmetric prior is:

\[
\alpha_0=1,\qquad \beta_0=1
\]

Therefore:

\[
\mathbb{E}[X]=\frac{1}{2}=0.5
\]

As evidence is accumulated, the reputation parameters are updated according to the positive and negative evidence mapping used by the trust model.

The Beta distribution provides a probabilistic representation of reliability rather than relying only on a fixed threshold.

### 2. Exponentially Weighted Moving Average (EWMA)

Device behaviour may vary over time. EWMA gives more importance to recent observations while retaining historical information.

The update equation is:

\[
S_t=\lambda X_t+(1-\lambda)S_{t-1}
\]

where:

- \(X_t\) is the current observation.
- \(S_{t-1}\) is the previous smoothed value.
- \(\lambda\) is the smoothing factor.

The project uses:

\[
\lambda=0.70
\]

A higher smoothing factor gives greater weight to recent observations. This helps the model respond to behavioural changes without allowing a single observation to completely replace historical context.

### 3. Statistical Deviation Using Z-Score

The Z-score measures how far an observation deviates from the mean in standard-deviation units.

\[
z=\frac{x-\mu}{\sigma}
\]

where:

- \(x\) is the observed value.
- \(\mu\) is the mean.
- \(\sigma\) is the standard deviation.

The project uses a deviation threshold of:

\[
|z|>2.5
\]

This threshold is used for z-score-related behavioural analysis. A deviation indicates unusual behaviour relative to the reference distribution; it does not automatically establish malicious activity.

### 4. Shannon Entropy

Shannon entropy measures uncertainty in a discrete behavioural distribution.

\[
H(P)=-\sum_{i=1}^{n}p_i\log_2(p_i)
\]

where \(p_i\) is the probability of the \(i\)-th behavioural category.

For example, categories may represent protocol types or packet-size classes.

- Lower entropy indicates a more concentrated distribution.
- Higher entropy indicates a more diverse distribution.

Entropy helps characterise behavioural variation within communication observations.

### 5. Jensen–Shannon Divergence (JSD)

Jensen–Shannon divergence compares two probability distributions and measures how different their behavioural patterns are.

For distributions \(P\) and \(Q\), define:

\[
M=\frac{1}{2}(P+Q)
\]

Then:

\[
JSD(P,Q)=
\frac{1}{2}D_{KL}(P\|M)
+
\frac{1}{2}D_{KL}(Q\|M)
\]

where the Kullback–Leibler divergence is:

\[
D_{KL}(P\|Q)=
\sum_i p_i\log\frac{p_i}{q_i}
\]

JSD is symmetric and bounded when calculated with the same logarithm base. It is used to compare behavioural distributions and quantify divergence.

### 6. Weighted Trust Fusion

The trust engine combines behavioural evidence related to:

- Failure behaviour
- Packet behaviour
- Behavioural divergence

The three components are combined using the report's configured weights:

\[
T_{\text{fused}}=
0.55T_f+0.25T_p+0.20T_d
\]

where \(T_f\), \(T_p\), and \(T_d\) denote the corresponding normalised trust-related component scores.

| Component | Weight |
|---|---:|
| Failure-related component | 0.55 |
| Packet-related component | 0.25 |
| Divergence-related component | 0.20 |
| **Total** | **1.00** |

The component transformations determine whether higher raw evidence corresponds to higher trust or higher risk; the fusion is applied to the normalised component scores used by the implementation.

### 7. Communication Graph Construction

The communication network is represented as a weighted directed graph:

\[
G=(V,E)
\]

where:

- \(V\) is the set of network entities.
- \(E\) is the set of directed communication relationships.

An edge:

\[
e_{ij}=(v_i,v_j)
\]

represents communication from entity \(v_i\) to entity \(v_j\).

The graph preserves communication direction and provides the structure required for network exposure analysis.

### 8. Edge Weight Calculation

For each directed communication pair, the project aggregates bytes, packets, and flows.

The raw edge weight is:

\[
W_{ij}^{raw}
=
\log\left(1+B_{ij}+P_{ij}+F_{ij}\right)
\]

where:

- \(B_{ij}\) is the aggregated byte count.
- \(P_{ij}\) is the aggregated packet count.
- \(F_{ij}\) is the aggregated flow count.

The logarithm reduces the influence of very large traffic values.

The raw weights are normalised globally:

\[
w_{ij}=
\frac{W_{ij}^{raw}}
{\max_{(u,v)\in E}W_{uv}^{raw}}
\]

For non-negative inputs and a positive global maximum:

\[
0\leq w_{ij}\leq 1
\]

This produces bounded edge weights for subsequent exposure calculations.

### 9. Bounded Risk Exposure

The system estimates exposure using multiplicative aggregation.

For a device \(v\) with contributing entities \(1,\ldots,n\):

\[
E(v)=1-\prod_{i=1}^{n}(1-w_i r_i)
\]

where:

- \(w_i\) is the normalised communication weight.
- \(r_i\) is the risk contribution of entity \(i\).
- \(w_i r_i\) is the individual exposure contribution.

The resulting exposure remains bounded:

\[
0\leq E(v)\leq 1
\]

This aggregation has several useful properties:

- Exposure remains within a defined range.
- Additional non-negative contributions increase or maintain exposure.
- The marginal effect of repeated contributions diminishes.
- The score does not grow without bound as it would under simple addition.

### 10. Multi-Hop Risk Propagation

Direct exposure considers the immediate communication relationships of a device.

Multi-hop propagation extends the analysis through further connected entities, allowing the system to investigate indirect network exposure.

| Parameter | Configuration |
|---|---:|
| Default propagation depth | 2 |
| Minimum depth | 0 |
| Maximum depth | 20 |

At each propagation step, exposure contributions are aggregated using the bounded multiplicative model.

The exact propagation recurrence is implementation-dependent and should be verified against the `ExposureCalculator` source before treating it as a formal algorithmic specification.

---

## Step-by-Step Processing Pipeline

The complete processing workflow is organised into four main algorithms.

### Algorithm 1 — Dataset Import and Validation

**Input:** Dataset file path

1. Verify that the requested path is inside the approved data directory.
2. Confirm that the input is a regular file.
3. Parse communication records.
4. Validate required fields and numeric values.
5. Identify valid and invalid records.
6. Persist valid observations.
7. Generate an import summary.

**Output:** Import statistics, validation counts, persisted observations, and processing time.

### Algorithm 2 — Device Trust Estimation

**Input:** Communication observations for a device

1. Extract failure-related evidence.
2. Analyse packet-related behaviour.
3. Calculate behavioural divergence.
4. Update Bayesian reputation from accumulated evidence.
5. Smooth behavioural signals using EWMA with \(\lambda=0.70\).
6. Apply weighted fusion using \(0.55\), \(0.25\), and \(0.20\).
7. Perform z-score-related deviation analysis using threshold \(2.5\).

**Output:** Device-level trust assessment.

### Algorithm 3 — Graph Construction

**Input:** Source, destination, bytes, packets, and flows

1. Identify communication entities.
2. Aggregate traffic for each directed source-destination pair.
3. Calculate raw edge weights.
4. Apply logarithmic scaling.
5. Normalise weights using the global maximum.
6. Construct the weighted directed graph.

**Output:** Communication graph with normalised edge weights.

### Algorithm 4 — Exposure Calculation

**Input:** Communication graph, device risk values, and propagation depth

1. Calculate direct exposure using bounded multiplicative aggregation.
2. Apply the selected propagation depth.
3. Aggregate indirect exposure through connected entities.
4. Store the final exposure score and assessment timestamp.
5. Make the result available through risk APIs.

**Output:** Device-level risk assessment.

---

## Dataset Profile

The project report records the following communication dataset profile:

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

The dataset contains a high proportion of zero-byte records. These records are not automatically treated as malicious or invalid, since their interpretation depends on the source dataset and protocol semantics.

Preprocessing includes missing-value detection, invalid-record handling, identifier normalisation, protocol validation, timestamp validation, duplicate analysis, numeric range checks, and justified address filtering.

---

## Technology Stack

| Category | Technologies |
|---|---|
| Programming Language | Java 21 |
| Backend Framework | Spring Boot |
| Build Tool | Maven |
| Database | PostgreSQL |
| API | REST |
| Development Tools | VS Code, IntelliJ IDEA, Postman |
| Version Control | Git, GitHub |

The report also identifies React, TypeScript, Vite, Cytoscape.js, and Apache ECharts as selected frontend and visualisation technologies. Their inclusion in the stack does not imply that the complete frontend integration has been fully implemented and validated.

---

## Backend Modules

The backend package root is `com.matrixiot`.

| Package | Responsibility |
|---|---|
| `config` | Application configuration |
| `controller` | REST endpoints |
| `dto` | Request and response objects |
| `evaluation` | Baseline comparison and evaluation metrics |
| `exception` | Exception handling |
| `graph` | Communication graph and exposure calculations |
| `ingestion` | Dataset import and validation |
| `mathematics` | Mathematical models |
| `model` | Entity classes |
| `repository` | Database operations |
| `service` | Business logic |
| `simulation` | Experiment support |

---

## Database Design

The persistence layer uses PostgreSQL.

| Table | Purpose |
|---|---|
| `devices` | Device identifiers and metadata |
| `device_observations` | Communication evidence and observation attributes |
| `risk_assessments` | Device exposure scores and timestamps |
| `experiment_runs` | Evaluation or simulation execution details |
| `evaluation_metrics` | Calculated model evaluation values |

The database supports storing observations, device-level assessments, experiment information, and evaluation outputs.

---

## REST API

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/datasets/import` | Import and validate communication records |
| POST | `/api/risks/analyze` | Execute risk analysis |
| GET | `/api/risks` | Retrieve stored risk assessments |
| GET | `/api/risks/devices/{deviceId}` | Retrieve a device-specific assessment |

The risk analysis endpoint supports configurable propagation depth, with a default of 2 and a valid range of 0 to 20.

---

## Evaluation and Results

MATRIX-IoT includes a comparative evaluation framework involving the proposed model and three baseline approaches.

| Model | Description |
|---|---|
| MATRIX-IoT | Proposed trust and network exposure framework |
| Fixed-Weight | Fixed-weight baseline |
| Beta-Reputation | Probabilistic reputation baseline |
| Z-Score | Statistical deviation baseline |

### Recorded MATRIX-IoT Results

| Metric | Result |
|---|---:|
| Accuracy | 83.33% |
| Precision | 55.56% |
| Recall | 78.95% |
| F1-score | 65.22% |
| ROC-AUC | 76.69% |
| PR-AUC | 41.55% |

The recorded experiment showed that MATRIX-IoT achieved the highest accuracy among the compared approaches. However, the Fixed-Weight baseline achieved higher ROC-AUC and PR-AUC.

These results are specific to the dataset and experimental configuration described in the report. They indicate that further work is needed to improve ranking performance and validate generalisation.

### Evaluation Metrics

The evaluation framework includes:

- Accuracy
- Precision
- Recall
- F1-score
- ROC-AUC
- PR-AUC
- Brier Score
- Expected Calibration Error (ECE)
- Maximum Calibration Error (MCE)

---

## Testing and Validation

The backend test suite recorded:

| Test Result | Count |
|---|---:|
| Total automated tests | 71 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |

The tests cover selected mathematical functionality, graph calculations, evaluation metrics, calibration, input validation, and API-related behaviour.

The test suite provides validation of the implemented components; it does not by itself establish production-scale performance or complete end-to-end dataset integration.

---

## Limitations

MATRIX-IoT is a research prototype and does not claim to be a production-grade IoT security platform.

- Trust scores are estimates derived from available evidence.
- A high trust score does not guarantee that a device is secure.
- Exposure accuracy depends on communication identifiers, observation completeness, and edge-weight semantics.
- Supervised evaluation requires verified ground-truth labels.
- The recorded comparison does not show superior ROC-AUC or PR-AUC over the Fixed-Weight baseline.
- Large-scale persistence and complete data-to-metrics integration require further verification.
- The complete frontend dashboard should not be considered integrated until implementation and testing are confirmed.
- Autonomous incident response and production-grade device isolation are outside the current scope.

---

## Future Scope

Potential future improvements include:

- Real-time IoT traffic ingestion
- Lightweight trust computation at IoT gateways
- Advanced temporal graph analysis
- Graph-based anomaly detection
- Explainable trust and exposure breakdowns
- Adaptive trust-weight selection
- Evaluation with verified labels and independent test sets
- Improved scalability for large IoT networks
- Privacy-aware device monitoring
- Complete dashboard integration

---

## Conclusion

MATRIX-IoT presents a mathematical and software-based framework for assessing IoT device trust and network exposure.

By combining behavioural evidence, Bayesian reputation, temporal smoothing, information-theoretic analysis, weighted communication graphs, and bounded risk propagation, the project explores a more contextual approach to device security assessment.

The modular Java and Spring Boot backend, supported by PostgreSQL persistence and an evaluation framework, provides a foundation for further research into explainable mathematical trust modelling for interconnected IoT environments.

---

**MATRIX-IoT — Assessing device trust through behaviour, mathematics, and network context.**
