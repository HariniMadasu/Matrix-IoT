import { useEffect, useMemo, useState } from "react";
import NetworkAnalysis from "./pages/NetworkAnalysis";
import ReactECharts from "echarts-for-react";
import {
  Activity,
  AlertTriangle,
  BarChart3,
  CheckCircle2,
  ChevronRight,
  Cpu,
  Database,
  Gauge,
  LayoutDashboard,
  Network,
  RefreshCw,
  Search,
  Shield,
  ShieldAlert,
  ShieldCheck,
  X
} from "lucide-react";

const API = "http://localhost:8080/api";

type Device = {
  id: number;
  externalDeviceId: string;
  deviceName?: string;
  deviceType?: string;
  manufacturer?: string;
  ipAddress?: string;
  macAddress?: string;
  networkZone?: string;
  status?: string;
  firstSeen?: string;
  lastSeen?: string;
  createdAt?: string;
  updatedAt?: string;
};

type Risk = {
  deviceId: number;
  externalDeviceId: string;
  trustScore?: number;
  trustAvailable?: boolean;
  directExposure?: number;
  multiHopExposure?: number;
  exposureScore?: number;
  analysisDepth?: number;
  contributingDevices?: string[];
  assessedAt?: string;
  explanation?: string;
};

type RiskCategory = "Low" | "Moderate" | "High" | "Unknown";

type Section =
  | "overview"
  | "topology"
  | "trust"
  | "evaluation"
  | "dataset"
  | "investigation";

type Metric = {
  label: string;
  value: number;
};

type RocPoint = {
  fpr: number;
  tpr: number;
};

type DatasetSummary = {
  totalRecords: number | null;
  sourceDevices: number | null;
  destinationDevices: number | null;
  protocols: number | null;
  classes: number | null;
  datasetSize: string;
  classCounts: Record<string, number>;
  protocolCounts: Record<string, number>;
  trafficTypeCounts: Record<string, number>;
};

async function request<T>(
  url: string,
  options?: RequestInit
): Promise<T> {
  const response = await fetch(url, {
    ...options,
    headers: {
      Accept: "application/json",
      ...(options?.headers || {})
    }
  });

  if (!response.ok) {
    const message = await response.text();
    throw new Error(`${response.status}: ${message || response.statusText}`);
  }

  return response.json() as Promise<T>;
}

function number(value: unknown): string {
  if (typeof value !== "number" || !Number.isFinite(value)) return "—";
  return value.toLocaleString(undefined, { maximumFractionDigits: 2 });
}

function normalizedScore(score?: number): number | null {
  if (typeof score !== "number" || !Number.isFinite(score)) return null;
  return score > 1 ? score / 100 : score;
}

function percent(value: unknown): string {
  if (typeof value !== "number" || !Number.isFinite(value)) return "—";
  const normalized = normalizedScore(value);
  return normalized === null ? "—" : `${(normalized * 100).toFixed(2)}%`;
}

function toHundred(value?: number): number | null {
  const normalized = normalizedScore(value);
  return normalized === null ? null : normalized * 100;
}

function riskLevel(score?: number): RiskCategory {
  const normalized = normalizedScore(score);
  if (normalized === null) return "Unknown";
  if (normalized >= 0.7) return "High";
  if (normalized >= 0.35) return "Moderate";
  return "Low";
}

function riskColor(level: string): string {
  if (level === "High") return "#E36F6B";
  if (level === "Moderate") return "#E6A04B";
  if (level === "Low") return "#48A879";
  return "#78838E";
}

function normalizedKey(value: string): string {
  return value.toLowerCase().replace(/[^a-z0-9]/g, "");
}

function pretty(value: string): string {
  return value
    .replace(/([a-z])([A-Z])/g, "$1 $2")
    .replace(/[_-]/g, " ")
    .replace(/\./g, " / ");
}

function numericValue(value: unknown): number | null {
  if (typeof value === "number") {
    return Number.isFinite(value) && value >= 0 ? value : null;
  }

  if (typeof value === "string" && value.trim() !== "") {
    const parsed = Number(value);
    return Number.isFinite(parsed) && parsed >= 0 ? parsed : null;
  }

  return null;
}

function flattenNumbers(value: unknown, prefix = ""): Metric[] {
  if (!value || typeof value !== "object") return [];

  const result: Metric[] = [];

  if (Array.isArray(value)) {
    value.forEach((item, index) => {
      result.push(...flattenNumbers(item, `${prefix}[${index}]`));
    });
    return result;
  }

  Object.entries(value as Record<string, unknown>).forEach(([key, item]) => {
    const label = prefix ? `${prefix}.${key}` : key;

    if (typeof item === "number" && Number.isFinite(item)) {
      result.push({ label, value: item });
    } else if (item && typeof item === "object") {
      result.push(...flattenNumbers(item, label));
    }
  });

  return result;
}

function findValue(value: unknown, acceptedKeys: string[]): unknown {
  if (!value || typeof value !== "object") return undefined;

  const accepted = new Set(acceptedKeys.map(normalizedKey));

  if (Array.isArray(value)) {
    for (const item of value) {
      const found = findValue(item, acceptedKeys);
      if (found !== undefined) return found;
    }
    return undefined;
  }

  const entries = Object.entries(value as Record<string, unknown>);

  for (const [key, child] of entries) {
    if (accepted.has(normalizedKey(key)) && child !== undefined) {
      return child;
    }
  }

  for (const [, child] of entries) {
    if (child && typeof child === "object") {
      const found = findValue(child, acceptedKeys);
      if (found !== undefined) return found;
    }
  }

  return undefined;
}

function findArray(value: unknown, acceptedKeys: string[]): unknown[] | null {
  if (!value || typeof value !== "object") return null;

  const accepted = new Set(acceptedKeys.map(normalizedKey));

  if (Array.isArray(value)) {
    for (const item of value) {
      const found = findArray(item, acceptedKeys);
      if (found) return found;
    }
    return null;
  }

  const entries = Object.entries(value as Record<string, unknown>);

  for (const [key, child] of entries) {
    if (accepted.has(normalizedKey(key)) && Array.isArray(child)) {
      return child;
    }
  }

  for (const [, child] of entries) {
    if (child && typeof child === "object") {
      const found = findArray(child, acceptedKeys);
      if (found) return found;
    }
  }

  return null;
}

/*
 * Converts common dataset-summary formats into category/count maps.
 * Supports:
 * 1. { TCP: 500, UDP: 300 }
 * 2. [{ name: "TCP", count: 500 }, ...]
 * 3. [{ proto: "TCP", count: 500 }, ...]
 * 4. [{ label: "normal", total: 500 }, ...]
 * 5. Arrays of category names, counted by occurrence.
 */
function convertCountMap(value: unknown): Record<string, number> {
  const result: Record<string, number> = {};

  if (!value || typeof value !== "object") return result;

  if (Array.isArray(value)) {
    value.forEach(item => {
      if (typeof item === "string" || typeof item === "number") {
        const key = String(item);
        result[key] = (result[key] ?? 0) + 1;
        return;
      }

      if (!item || typeof item !== "object") return;

      if (Array.isArray(item)) {
        if (item.length < 2) return;

        const name = String(item[0]);
        const count = numericValue(item[1]);

        if (count !== null) {
          result[name] = (result[name] ?? 0) + count;
        }
        return;
      }

      const row = item as Record<string, unknown>;

      const name =
        row.name ??
        row.label ??
        row.protocol ??
        row.proto ??
        row.type ??
        row.trafficType ??
        row.traffic_type ??
        row.flowType ??
        row.class ??
        row.category ??
        row.key;

      const count = numericValue(
        row.count ??
        row.total ??
        row.frequency ??
        row.records ??
        row.recordCount ??
        row.flowCount ??
        row.value
      );

      if (name !== undefined && count !== null) {
        const key = String(name);
        result[key] = (result[key] ?? 0) + count;
      }
    });

    return result;
  }

  Object.entries(value as Record<string, unknown>).forEach(([name, raw]) => {
    const count =
      raw && typeof raw === "object"
        ? numericValue(
            (raw as Record<string, unknown>).count ??
            (raw as Record<string, unknown>).total ??
            (raw as Record<string, unknown>).frequency ??
            (raw as Record<string, unknown>).records ??
            (raw as Record<string, unknown>).value
          )
        : numericValue(raw);

    if (count !== null) {
      result[name] = count;
    }
  });

  return result;
}

function findCountMap(
  value: unknown,
  acceptedKeys: string[]
): Record<string, number> {
  if (!value || typeof value !== "object") return {};

  const accepted = new Set(acceptedKeys.map(normalizedKey));

  if (Array.isArray(value)) {
    for (const item of value) {
      const found = findCountMap(item, acceptedKeys);
      if (Object.keys(found).length) return found;
    }
    return {};
  }

  const entries = Object.entries(value as Record<string, unknown>);

  for (const [key, child] of entries) {
    if (accepted.has(normalizedKey(key))) {
      const result = convertCountMap(child);
      if (Object.keys(result).length) return result;
    }
  }

  for (const [, child] of entries) {
    if (child && typeof child === "object") {
      const found = findCountMap(child, acceptedKeys);
      if (Object.keys(found).length) return found;
    }
  }

  return {};
}

/*
 * Handles summaries that contain individual flow records instead of
 * pre-aggregated traffic-type counts. Each record is grouped by its
 * actual traffic-type field.
 */
function findGroupedFieldCounts(
  value: unknown,
  acceptedFields: string[]
): Record<string, number> {
  if (!value || typeof value !== "object") return {};

  const accepted = new Set(acceptedFields.map(normalizedKey));

  if (Array.isArray(value)) {
    const result: Record<string, number> = {};

    value.forEach(row => {
      if (!row || typeof row !== "object" || Array.isArray(row)) return;

      const record = row as Record<string, unknown>;
      const entry = Object.entries(record).find(([key]) =>
        accepted.has(normalizedKey(key))
      );

      if (!entry || entry[1] === null || entry[1] === undefined) return;

      const name = String(entry[1]).trim();
      if (!name) return;

      result[name] = (result[name] ?? 0) + 1;
    });

    if (Object.keys(result).length) return result;

    for (const item of value) {
      const nested = findGroupedFieldCounts(item, acceptedFields);
      if (Object.keys(nested).length) return nested;
    }

    return {};
  }

  for (const child of Object.values(value as Record<string, unknown>)) {
    if (child && typeof child === "object") {
      const nested = findGroupedFieldCounts(child, acceptedFields);
      if (Object.keys(nested).length) return nested;
    }
  }

  return {};
}

function extractTrafficTypeCounts(value: unknown): Record<string, number> {
  const aggregated = findCountMap(value, [
    "trafficTypeCounts",
    "traffic_type_counts",
    "trafficTypeCount",
    "trafficTypeDistribution",
    "traffic_type_distribution",
    "trafficTypes",
    "traffic_types",
    "typeCounts",
    "type_counts",
    "typeCount",
    "typeDistribution",
    "type_distribution",
    "flowTypeCounts",
    "flow_type_counts",
    "flowTypes",
    "flow_types",
    "types"
  ]);

  if (Object.keys(aggregated).length) return aggregated;

  return findGroupedFieldCounts(value, [
    "trafficType",
    "traffic_type",
    "flowType",
    "flow_type",
    "type"
  ]);
}

function formatBytes(bytes: number | null): string {
  if (bytes === null || !Number.isFinite(bytes)) return "Not recorded";
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 ** 2) return `${(bytes / 1024).toFixed(2)} KB`;
  if (bytes < 1024 ** 3) return `${(bytes / 1024 ** 2).toFixed(2)} MB`;
  return `${(bytes / 1024 ** 3).toFixed(2)} GB`;
}

function parseDatasetSummary(value: unknown): DatasetSummary {
  const totalRecords = numericValue(findValue(value, [
    "totalRecords", "records", "recordCount",
    "totalFlows", "flowCount", "rows", "totalRows"
  ]));

  const sourceDevices = numericValue(findValue(value, [
    "uniqueSourceIps", "sourceIpCount",
    "sourceDevices", "uniqueSources", "sourceCount"
  ]));

  const destinationDevices = numericValue(findValue(value, [
    "uniqueDestinationIps", "destinationIpCount",
    "destinationDevices", "uniqueDestinations", "destinationCount"
  ]));

  const classCounts = findCountMap(value, [
    "labelCounts",
    "classCounts",
    "activityCounts",
    "trafficClassCounts",
    "classificationCounts",
    "labelDistribution",
    "labels",
    "classes"
  ]);

  const protocolCounts = findCountMap(value, [
    "protocolCounts",
    "protocolDistribution",
    "protocolFrequency",
    "protocolStats",
    "protoCounts",
    "protoDistribution",
    "protocols"
  ]);

  const trafficTypeCounts = extractTrafficTypeCounts(value);

  const protocols = numericValue(findValue(value, [
    "protocolCount", "uniqueProtocols", "protocolsCount"
  ]));

  const classCount = numericValue(findValue(value, [
    "classCount", "numberOfClasses", "uniqueLabels"
  ]));

  const size = numericValue(findValue(value, [
    "datasetSizeBytes", "fileSizeBytes", "sizeBytes", "fileSize"
  ]));

  return {
    totalRecords,
    sourceDevices,
    destinationDevices,
    protocols: protocols ?? (
      Object.keys(protocolCounts).length || null
    ),
    classes: classCount ?? (
      Object.keys(classCounts).length || null
    ),
    datasetSize: formatBytes(size),
    classCounts,
    protocolCounts,
    trafficTypeCounts
  };
}

/*
 * ROC extraction supports:
 * - Arrays of [FPR, TPR] pairs.
 * - Arrays of objects containing FPR and TPR.
 * - Separate FPR and TPR arrays.
 * - Prediction records containing true labels and prediction scores.
 * - Separate true-label and score arrays.
 *
 * A confusion matrix or AUC value alone is never used to invent a curve.
 */
function extractRocPoints(value: unknown): RocPoint[] {
  const coordinateKeys = [
    "rocCurve",
    "rocPoints",
    "rocData",
    "roc_curve",
    "roc_points",
    "rocCoordinates",
    "rocCurvePoints"
  ];

  const fprKeys = [
    "fpr",
    "falsePositiveRate",
    "falsePositiveRates",
    "false_positive_rate",
    "false_positive_rates"
  ];

  const tprKeys = [
    "tpr",
    "truePositiveRate",
    "truePositiveRates",
    "true_positive_rate",
    "true_positive_rates"
  ];

  const toRate = (raw: unknown): number | null => {
    const parsed = Number(raw);
    if (!Number.isFinite(parsed)) return null;
    const normalized = parsed > 1 ? parsed / 100 : parsed;
    return normalized >= 0 && normalized <= 1 ? normalized : null;
  };

  const cleanPoints = (points: RocPoint[]): RocPoint[] => {
    const unique = new Map<string, RocPoint>();

    points.forEach(point => {
      unique.set(
        `${point.fpr.toFixed(8)}-${point.tpr.toFixed(8)}`,
        point
      );
    });

    return Array.from(unique.values()).sort(
      (a, b) => a.fpr - b.fpr || a.tpr - b.tpr
    );
  };

  const pointsFromRows = (rows: unknown[]): RocPoint[] => {
    const points: RocPoint[] = [];

    rows.forEach(row => {
      let rawFpr: unknown;
      let rawTpr: unknown;

      if (Array.isArray(row) && row.length >= 2) {
        rawFpr = row[0];
        rawTpr = row[1];
      } else if (row && typeof row === "object") {
        const item = row as Record<string, unknown>;

        rawFpr =
          item.fpr ??
          item.falsePositiveRate ??
          item.false_positive_rate ??
          item.falsePositive ??
          item.x;

        rawTpr =
          item.tpr ??
          item.truePositiveRate ??
          item.true_positive_rate ??
          item.truePositive ??
          item.y;
      }

      const fpr = toRate(rawFpr);
      const tpr = toRate(rawTpr);

      if (fpr !== null && tpr !== null) {
        points.push({ fpr, tpr });
      }
    });

    return cleanPoints(points);
  };

  const findParallelCoordinates = (node: unknown): RocPoint[] => {
    if (!node || typeof node !== "object") return [];

    if (Array.isArray(node)) {
      for (const item of node) {
        const found = findParallelCoordinates(item);
        if (found.length >= 2) return found;
      }
      return [];
    }

    const record = node as Record<string, unknown>;
    const entries = Object.entries(record);

    const fprEntry = entries.find(([key]) =>
      fprKeys.map(normalizedKey).includes(normalizedKey(key))
    );

    const tprEntry = entries.find(([key]) =>
      tprKeys.map(normalizedKey).includes(normalizedKey(key))
    );

    if (
      fprEntry &&
      tprEntry &&
      Array.isArray(fprEntry[1]) &&
      Array.isArray(tprEntry[1])
    ) {
      const fprValues = fprEntry[1] as unknown[];
      const tprValues = tprEntry[1] as unknown[];
      const points: RocPoint[] = [];

      for (let i = 0; i < Math.min(fprValues.length, tprValues.length); i++) {
        const fpr = toRate(fprValues[i]);
        const tpr = toRate(tprValues[i]);

        if (fpr !== null && tpr !== null) {
          points.push({ fpr, tpr });
        }
      }

      if (points.length >= 2) return cleanPoints(points);
    }

    for (const child of Object.values(record)) {
      if (child && typeof child === "object") {
        const found = findParallelCoordinates(child);
        if (found.length >= 2) return found;
      }
    }

    return [];
  };

  // First, check explicit ROC coordinate arrays.
  for (const key of coordinateKeys) {
    const rows = findArray(value, [key]);
    if (rows?.length) {
      const points = pointsFromRows(rows);
      if (points.length >= 2) return points;
    }
  }

  // Then check formats such as { fpr: [...], tpr: [...] }.
  const parallelPoints = findParallelCoordinates(value);
  if (parallelPoints.length >= 2) return parallelPoints;

  // Next, check prediction records with labels and scores in each row.
  const predictionRows = findArray(value, [
    "predictions",
    "predictionResults",
    "scoredPredictions",
    "evaluationRecords",
    "predictionDetails",
    "testPredictions",
    "predictionData"
  ]);

  const scored: { score: number; positive: boolean }[] = [];

  if (predictionRows?.length) {
    predictionRows.forEach(row => {
      if (!row || typeof row !== "object" || Array.isArray(row)) return;

      const item = row as Record<string, unknown>;

      const label =
        item.actualLabel ??
        item.trueLabel ??
        item.groundTruth ??
        item.actual ??
        item.label ??
        item.yTrue ??
        item.y_true;

      const rawScore =
        item.predictionScore ??
        item.predictedProbability ??
        item.probability ??
        item.attackProbability ??
        item.riskProbability ??
        item.positiveProbability ??
        item.score ??
        item.yScore ??
        item.y_score;

      const score = Number(rawScore);

      if (label === undefined || !Number.isFinite(score)) return;

      const labelText = String(label).trim().toLowerCase();

      const positive = [
        "1", "attack", "scanning", "malicious",
        "anomaly", "positive", "true"
      ].includes(labelText);

      const negative = [
        "0", "normal", "benign", "negative", "false"
      ].includes(labelText);

      if (positive || negative) {
        scored.push({ score, positive });
      }
    });
  }

  // Also support separate arrays, e.g. y_true and y_score.
  if (!scored.length) {
    const labels = findArray(value, [
      "yTrue",
      "y_true",
      "trueLabels",
      "actualLabels",
      "groundTruth",
      "groundTruthLabels",
      "testLabels"
    ]);

    const scores = findArray(value, [
      "yScore",
      "y_score",
      "yScores",
      "y_scores",
      "predictionScores",
      "predictedProbabilities",
      "probabilityScores",
      "attackProbabilities",
      "positiveProbabilities"
    ]);

    if (labels?.length && scores?.length) {
      for (let i = 0; i < Math.min(labels.length, scores.length); i++) {
        const labelText = String(labels[i]).trim().toLowerCase();
        const positive = [
          "1", "attack", "scanning", "malicious",
          "anomaly", "positive", "true"
        ].includes(labelText);
        const negative = [
          "0", "normal", "benign", "negative", "false"
        ].includes(labelText);

        const score = Number(scores[i]);

        if ((positive || negative) && Number.isFinite(score)) {
          scored.push({ score, positive });
        }
      }
    }
  }

  const positives = scored.filter(x => x.positive).length;
  const negatives = scored.length - positives;

  if (!positives || !negatives) return [];

  scored.sort((a, b) => b.score - a.score);

  const points: RocPoint[] = [{ fpr: 0, tpr: 0 }];

  let tp = 0;
  let fp = 0;
  let index = 0;

  while (index < scored.length) {
    const threshold = scored[index].score;

    while (
      index < scored.length &&
      scored[index].score === threshold
    ) {
      if (scored[index].positive) tp++;
      else fp++;

      index++;
    }

    points.push({
      fpr: fp / negatives,
      tpr: tp / positives
    });
  }

  return cleanPoints(points);
}

function extractConfusionOperatingPoint(
  value: unknown
): RocPoint | null {
  const matrix = findArray(value, [
    "confusionMatrix",
    "confusion_matrix"
  ]);

  if (
    !matrix ||
    matrix.length !== 2 ||
    !matrix.every(
      row => Array.isArray(row) && row.length === 2
    )
  ) return null;

  const [[tnRaw, fpRaw], [fnRaw, tpRaw]] =
    matrix as unknown as [[unknown, unknown], [unknown, unknown]];

  const tn = Number(tnRaw);
  const fp = Number(fpRaw);
  const fn = Number(fnRaw);
  const tp = Number(tpRaw);

  if (![tn, fp, fn, tp].every(
    n => Number.isFinite(n) && n >= 0
  )) return null;

  if (tn + fp === 0 || tp + fn === 0) return null;

  return {
    fpr: fp / (fp + tn),
    tpr: tp / (tp + fn)
  };
}

function extractRiskClassCounts(
  value: unknown
): { low: number; high: number } | null {
  if (!value || typeof value !== "object" || Array.isArray(value)) {
    return null;
  }

  const rows = value as Record<string, unknown>;

  const entries = Object.entries(rows).map(([key, item]) => [
    normalizedKey(key),
    item
  ] as const);

  const get = (...keys: string[]) =>
    entries.find(([key]) => keys.includes(key))?.[1];

  const low = numericValue(get("low", "normal", "benign", "lowrisk"));
  const high = numericValue(get("high", "attack", "malicious", "highrisk"));

  if (low !== null && high !== null) return { low, high };

  const tn = numericValue(get("tn", "truenegative"));
  const fp = numericValue(get("fp", "falsepositive"));
  const fn = numericValue(get("fn", "falsenegative"));
  const tp = numericValue(get("tp", "truepositive"));

  if (tn !== null && fp !== null && fn !== null && tp !== null) {
    return { low: tn + fn, high: fp + tp };
  }

  for (const child of Object.values(rows)) {
    if (child && typeof child === "object") {
      const nested = extractRiskClassCounts(child);
      if (nested) return nested;
    }
  }

  return null;
}

function extractRiskClassDistribution(
  value: unknown
): { low: number; high: number } | null {
  if (!value || typeof value !== "object") return null;

  const preferred = [
    "predictedClassCounts",
    "predictionCounts",
    "classificationCounts",
    "riskDistribution",
    "predictedDistribution",
    "classDistribution"
  ];

  const rows = value as Record<string, unknown>;

  for (const [key, child] of Object.entries(rows)) {
    if (preferred.includes(normalizedKey(key))) {
      const result = extractRiskClassCounts(child);
      if (result) return result;
    }

    if (child && typeof child === "object") {
      const nested = extractRiskClassDistribution(child);
      if (nested) return nested;
    }
  }

  return null;
}

function StatCard({
  label,
  value,
  detail,
  icon: Icon
}: {
  label: string;
  value: string;
  detail: string;
  icon: typeof Cpu;
}) {
  return (
    <div className="stat-card">
      <div className="stat-top">
        <span>{label}</span>
        <Icon size={18} />
      </div>
      <div className="stat-value">{value}</div>
      <div className="stat-detail">{detail}</div>
    </div>
  );
}

function Panel({
  title,
  subtitle,
  children,
  action
}: {
  title: string;
  subtitle?: string;
  children: React.ReactNode;
  action?: React.ReactNode;
}) {
  return (
    <section className="panel">
      <div className="panel-heading">
        <div>
          <h3>{title}</h3>
          {subtitle && <p>{subtitle}</p>}
        </div>
        {action}
      </div>
      {children}
    </section>
  );
}

function Detail({
  label,
  value
}: {
  label: string;
  value: string;
}) {
  return (
    <div className="detail-row">
      <span>{label}</span>
      <strong>{value}</strong>
    </div>
  );
}

function DevicePicker({
  devices,
  search,
  setSearch,
  selectedId,
  setSelectedId,
  loading
}: {
  devices: Device[];
  search: string;
  setSearch: (value: string) => void;
  selectedId: number | null;
  setSelectedId: (value: number) => void;
  loading: boolean;
}) {
  return (
    <Panel
      title="Device selector"
      subtitle="Search by device ID, external ID, name or IP address"
    >
      <div className="picker-controls">
        <div className="search-box">
          <Search size={17} />
          <input
            value={search}
            onChange={e => setSearch(e.target.value)}
            placeholder="Search devices..."
          />
          {search && (
            <button onClick={() => setSearch("")}>
              <X size={15} />
            </button>
          )}
        </div>

        <select
          value={selectedId ?? ""}
          onChange={e => setSelectedId(Number(e.target.value))}
          disabled={loading || devices.length === 0}
        >
          {devices.map(d => (
            <option key={d.id} value={d.id}>
              #{d.id} · {d.ipAddress || d.externalDeviceId}
            </option>
          ))}
        </select>

        <span className="picker-count">
          {devices.length.toLocaleString()} results
        </span>
      </div>

      {devices.length === 0 && (
        <div className="empty-state">No matching devices.</div>
      )}
    </Panel>
  );
}

function FlaggedRiskTable({
  risks,
  onSelect
}: {
  risks: Risk[];
  onSelect: (id: number) => void;
}) {
  if (!risks.length) {
    return (
      <div className="empty-state">
        No moderate- or high-risk devices are currently flagged.
      </div>
    );
  }

  const sorted = [...risks].sort((a, b) =>
    new Date(b.assessedAt || 0).getTime() -
    new Date(a.assessedAt || 0).getTime()
  );

  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Device</th>
            <th>Risk level</th>
            <th>Exposure score</th>
            <th>Detected / assessed at</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {sorted.map(risk => {
            const level = riskLevel(risk.exposureScore);

            return (
              <tr key={risk.deviceId}>
                <td className="mono">
                  {risk.externalDeviceId || risk.deviceId}
                </td>
                <td>
                  <span className={`risk-pill ${level.toLowerCase()}`}>
                    {level}
                  </span>
                </td>
                <td>{number(risk.exposureScore)}</td>
                <td>
                  {risk.assessedAt
                    ? new Date(risk.assessedAt).toLocaleString()
                    : "—"}
                </td>
                <td>
                  <button
                    className="table-action"
                    onClick={() => onSelect(risk.deviceId)}
                  >
                    Inspect <ChevronRight size={13} />
                  </button>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

function DeviceDetails({
  device,
  risk
}: {
  device: Device;
  risk: Risk | null;
}) {
  const fields: [string, string][] = [
    ["Database ID", String(device.id)],
    ["External device ID", device.externalDeviceId],
    ["Device name", device.deviceName || "—"],
    ["Device type", device.deviceType || "—"],
    ["Manufacturer", device.manufacturer || "—"],
    ["IP address", device.ipAddress || "—"],
    ["MAC address", device.macAddress || "—"],
    ["Network zone", device.networkZone || "—"],
    ["Status", device.status || "—"],
    ["First seen", device.firstSeen || "—"],
    ["Last seen", device.lastSeen || "—"],
    ["Created at", device.createdAt || "—"],
    ["Updated at", device.updatedAt || "—"]
  ];

  return (
    <div className="detail-stack">
      {risk && (
        <div className="device-score-row">
          <div>
            <span>Trust score</span>
            <strong>{number(risk.trustScore)}</strong>
          </div>
          <div>
            <span>Exposure score</span>
            <strong>{number(risk.exposureScore)}</strong>
          </div>
          <span className={`risk-pill ${riskLevel(risk.exposureScore).toLowerCase()}`}>
            {riskLevel(risk.exposureScore)}
          </span>
        </div>
      )}

      {fields.map(([label, value]) => (
        <Detail key={label} label={label} value={value} />
      ))}
    </div>
  );
}

export default function App() {
  const [section, setSection] = useState<Section>("overview");
  const [devices, setDevices] = useState<Device[]>([]);
  const [risks, setRisks] = useState<Risk[]>([]);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [search, setSearch] = useState("");
  const [evaluation, setEvaluation] = useState<unknown>(null);
  const [datasetSummary, setDatasetSummary] = useState<DatasetSummary | null>(null);

  const [loadingDevices, setLoadingDevices] = useState(true);
  const [loadingRisk, setLoadingRisk] = useState(false);
  const [loadingEvaluation, setLoadingEvaluation] = useState(false);

  const [error, setError] = useState("");
  const [evaluationError, setEvaluationError] = useState("");
  const [riskError, setRiskError] = useState("");
  const [datasetError, setDatasetError] = useState("");
  const [lastUpdated, setLastUpdated] = useState("");

  const selectedDevice =
    devices.find(d => d.id === selectedId) || null;

  const selectedRisk =
    risks.find(r => r.deviceId === selectedId) || null;

  const filteredDevices = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return devices;

    return devices.filter(d =>
      String(d.id).includes(q) ||
      (d.externalDeviceId || "").toLowerCase().includes(q) ||
      (d.ipAddress || "").toLowerCase().includes(q) ||
      (d.deviceName || "").toLowerCase().includes(q)
    );
  }, [devices, search]);

  const riskCounts = useMemo(() => {
    const counts = { Low: 0, Moderate: 0, High: 0, Unknown: 0 };

    risks.forEach(r => {
      counts[riskLevel(r.exposureScore)]++;
    });

    return counts;
  }, [risks]);

  const validTrustScores = useMemo(
    () => risks.filter(r =>
      typeof r.trustScore === "number" &&
      Number.isFinite(r.trustScore)
    ),
    [risks]
  );

  const meanTrustScore = useMemo(() => {
    if (!validTrustScores.length) return null;

    return validTrustScores.reduce(
      (sum, r) => sum + (r.trustScore ?? 0),
      0
    ) / validTrustScores.length;
  }, [validTrustScores]);

  const trustExposureSummary = useMemo(() => {
    return {
      trustNodes: risks.filter(
        r => r.trustScore !== undefined && r.trustScore !== null
      ).length,

      directNodes: risks.filter(
        r => typeof r.directExposure === "number" && r.directExposure > 0
      ).length,

      totalExposureNodes: risks.filter(
        r => typeof r.exposureScore === "number" && r.exposureScore > 0
      ).length,

      multiHopNodes: risks.filter(
        r => typeof r.multiHopExposure === "number" && r.multiHopExposure > 0
      ).length,

      averageTrust: meanTrustScore === null
        ? null
        : toHundred(meanTrustScore),

      averageDirect: risks.filter(
        r => typeof r.directExposure === "number"
      ).length
        ? risks.reduce(
            (sum, r) => sum + (toHundred(r.directExposure) ?? 0),
            0
          ) / risks.filter(
            r => typeof r.directExposure === "number"
          ).length
        : null,

      averageTotal: risks.filter(
        r => typeof r.exposureScore === "number"
      ).length
        ? risks.reduce(
            (sum, r) => sum + (toHundred(r.exposureScore) ?? 0),
            0
          ) / risks.filter(
            r => typeof r.exposureScore === "number"
          ).length
        : null,

      averageMultiHop: risks.filter(
        r => typeof r.multiHopExposure === "number"
      ).length
        ? risks.reduce(
            (sum, r) => sum + (toHundred(r.multiHopExposure) ?? 0),
            0
          ) / risks.filter(
            r => typeof r.multiHopExposure === "number"
          ).length
        : null
    };
  }, [risks, meanTrustScore]);

  const assessedDeviceCount = useMemo(() => {
    const deviceIds = new Set(devices.map(d => d.id));
    const assessedIds = new Set(
      risks.filter(r => deviceIds.has(r.deviceId)).map(r => r.deviceId)
    );
    return assessedIds.size;
  }, [devices, risks]);

  const assessmentCoverage = devices.length
    ? (assessedDeviceCount / devices.length) * 100
    : 0;

  const evaluationMetrics = useMemo(() => {
    const accepted = [
      "accuracy", "precision", "recall", "f1score",
      "specificity", "auc", "balancedaccuracy", "mcc"
    ];

    const found = flattenNumbers(evaluation).filter(item => {
      const key = normalizedKey(item.label);
      return accepted.some(metric => key.endsWith(metric));
    });

    const unique = new Map<string, Metric>();

    found.forEach(item => {
      if (!unique.has(item.label)) unique.set(item.label, item);
    });

    return Array.from(unique.values()).filter(item =>
      item.value >= 0 && item.value <= 100
    );
  }, [evaluation]);

  const rocPoints = useMemo(
    () => extractRocPoints(evaluation),
    [evaluation]
  );

  const rocOperatingPoint = useMemo(
    () => extractConfusionOperatingPoint(evaluation),
    [evaluation]
  );

  const evaluationClassCounts = useMemo(
    () => extractRiskClassDistribution(evaluation),
    [evaluation]
  );

  const displayedRiskClassCounts = evaluationClassCounts ?? {
    low: riskCounts.Low,
    high: riskCounts.High
  };

  const aucMetric = useMemo(
    () => evaluationMetrics.find(item =>
      normalizedKey(item.label).endsWith("auc")
    ),
    [evaluationMetrics]
  );

  const riskCategoryTrend = useMemo(() => {
    const groups = new Map<
      string,
      { High: number; Moderate: number; Low: number }
    >();

    risks.forEach(risk => {
      if (!risk.assessedAt) return;

      const date = new Date(risk.assessedAt);
      if (Number.isNaN(date.getTime())) return;

      const key = date.toLocaleDateString();

      if (!groups.has(key)) {
        groups.set(key, { High: 0, Moderate: 0, Low: 0 });
      }

      const level = riskLevel(risk.exposureScore);
      if (level !== "Unknown") groups.get(key)![level]++;
    });

    return Array.from(groups.entries());
  }, [risks]);

  const trustDistribution = useMemo(() => {
    const bins = [
      { name: "0–20", min: 0, max: 20, count: 0 },
      { name: "20–40", min: 20, max: 40, count: 0 },
      { name: "40–60", min: 40, max: 60, count: 0 },
      { name: "60–80", min: 60, max: 80, count: 0 },
      { name: "80–100", min: 80, max: 100.000001, count: 0 }
    ];

    validTrustScores.forEach(r => {
      const score = toHundred(r.trustScore);
      if (score === null) return;

      const bin = bins.find(b => score >= b.min && score < b.max);
      if (bin) bin.count++;
    });

    return bins;
  }, [validTrustScores]);

  const exposurePoints = useMemo(() => risks
    .filter(r =>
      typeof r.directExposure === "number" &&
      typeof r.multiHopExposure === "number"
    )
    .map(r => ({
      name: r.externalDeviceId || String(r.deviceId),
      value: [
        toHundred(r.directExposure)!,
        toHundred(r.multiHopExposure)!,
        toHundred(r.exposureScore) ?? 0
      ],
      itemStyle: {
        color: riskColor(riskLevel(r.exposureScore))
      }
    })),
    [risks]
  );

  const riskNetwork = useMemo(() => {
    let links = 0;
    risks.forEach(r => {
      links += r.contributingDevices?.length ?? 0;
    });
    return { links };
  }, [risks]);

  async function loadDevices() {
    setLoadingDevices(true);
    setError("");

    try {
      const data = await request<Device[]>(`${API}/devices`);
      const sorted = [...data].sort((a, b) => a.id - b.id);

      setDevices(sorted);

      setSelectedId(current =>
        current !== null && sorted.some(d => d.id === current)
          ? current
          : sorted[0]?.id ?? null
      );

      setLastUpdated(new Date().toLocaleTimeString());
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not load devices");
    } finally {
      setLoadingDevices(false);
    }
  }

  async function runRiskAnalysis() {
    setLoadingRisk(true);
    setRiskError("");

    try {
      const data = await request<Risk[]>(
        `${API}/risks/analyze?propagationSteps=3`,
        { method: "POST" }
      );

      setRisks(Array.isArray(data) ? data : []);
      setLastUpdated(new Date().toLocaleTimeString());
    } catch (e) {
      setRiskError(e instanceof Error ? e.message : "Risk analysis failed");
    } finally {
      setLoadingRisk(false);
    }
  }

  async function runEvaluation() {
    setLoadingEvaluation(true);
    setEvaluationError("");

    try {
      const data = await request<unknown>(
        `${API}/evaluations/run?datasetName=${encodeURIComponent(
          "ToN-IoT:Network_dataset_1.csv"
        )}&threshold=0.5`,
        { method: "POST" }
      );

      setEvaluation(data);
    } catch (e) {
      setEvaluationError(
        e instanceof Error ? e.message : "Evaluation failed"
      );
    } finally {
      setLoadingEvaluation(false);
    }
  }

  async function loadDatasetSummary() {
    setDatasetError("");

    try {
      const response = await fetch("/matrix-data/dataset-summary.json");

      if (!response.ok) {
        throw new Error("dataset-summary.json could not be loaded");
      }

      const data = await response.json();
      setDatasetSummary(parseDatasetSummary(data));
    } catch (e) {
      setDatasetError(
        e instanceof Error ? e.message : "Could not load dataset summary"
      );
    }
  }

  async function refreshAll() {
    await Promise.all([loadDevices(), runRiskAnalysis()]);
  }

  useEffect(() => {
    void loadDevices();
    void runRiskAnalysis();
    void loadDatasetSummary();
  }, []) 
  const overviewRiskTrendOption = {
    tooltip: { trigger: "axis" },
    legend: {
      top: 4,
      textStyle: { color: "#AAB3BD" },
      data: ["High risk", "Moderate risk", "Low risk"]
    },
    grid: { left: 58, right: 25, top: 50, bottom: 55, containLabel: true },
    xAxis: {
      type: "category",
      boundaryGap: false,
      data: riskCategoryTrend.map(([date]) => date),
      axisLabel: { color: "#AAB3BD", hideOverlap: true },
      axisLine: { lineStyle: { color: "#39434D" } }
    },
    yAxis: {
      type: "value",
      min: 0,
      minInterval: 1,
      name: "Devices",
      axisLabel: { color: "#AAB3BD" },
      splitLine: { lineStyle: { color: "#2C353E" } }
    },
    series: [
      {
        name: "High risk",
        type: "line",
        smooth: true,
        symbol: "circle",
        symbolSize: 7,
        data: riskCategoryTrend.map(([, counts]) => counts.High),
        lineStyle: { width: 2.5, color: "#E36F6B" },
        itemStyle: { color: "#E36F6B" }
      },
      {
        name: "Moderate risk",
        type: "line",
        smooth: true,
        symbol: "circle",
        symbolSize: 7,
        data: riskCategoryTrend.map(([, counts]) => counts.Moderate),
        lineStyle: { width: 2.5, color: "#E6A04B" },
        itemStyle: { color: "#E6A04B" }
      },
      {
        name: "Low risk",
        type: "line",
        smooth: true,
        symbol: "circle",
        symbolSize: 7,
        data: riskCategoryTrend.map(([, counts]) => counts.Low),
        lineStyle: { width: 2.5, color: "#48A879" },
        itemStyle: { color: "#48A879" }
      }
    ]
  };

  const riskOption = {
    tooltip: { trigger: "axis", axisPointer: { type: "shadow" } },
    grid: { left: 85, right: 25, top: 20, bottom: 25 },
    xAxis: {
      type: "value",
      minInterval: 1,
      axisLabel: { color: "#AAB3BD" },
      splitLine: { lineStyle: { color: "#2C353E" } }
    },
    yAxis: {
      type: "category",
      data: ["Unknown", "Low", "Moderate", "High"],
      axisLabel: { color: "#AAB3BD" },
      axisLine: { lineStyle: { color: "#39434D" } }
    },
    series: [{
      type: "bar",
      barWidth: "48%",
      data: [
        { value: riskCounts.Unknown, itemStyle: { color: "#66717D" } },
        { value: riskCounts.Low, itemStyle: { color: "#48A879" } },
        { value: riskCounts.Moderate, itemStyle: { color: "#E6A04B" } },
        { value: riskCounts.High, itemStyle: { color: "#E36F6B" } }
      ],
      label: { show: true, position: "right", color: "#DCE2E8" },
      itemStyle: { borderRadius: [0, 5, 5, 0] }
    }]
  };

  const trustExposureSummaryOption = {
    tooltip: {
      trigger: "axis",
      axisPointer: { type: "shadow" },
      formatter: (params: any[]) => {
        const item = params[0];
        return `${item.axisValue}<br/>Devices: ${number(item.value)}`;
      }
    },
    grid: { left: 65, right: 25, top: 35, bottom: 75, containLabel: true },
    xAxis: {
      type: "category",
      data: [
        "Trust\nnodes",
        "Direct\nexposure",
        "Total\nexposure",
        "Multi-hop\nexposure"
      ],
      axisLabel: {
        color: "#AAB3BD",
        interval: 0,
        rotate: 0,
        fontSize: 11,
        lineHeight: 15,
        hideOverlap: false,
        margin: 14
      },
      axisLine: { lineStyle: { color: "#39434D" } }
    },
    yAxis: {
      type: "value",
      min: 0,
      minInterval: 1,
      name: "Number of devices",
      axisLabel: { color: "#AAB3BD" },
      splitLine: { lineStyle: { color: "#2C353E" } }
    },
    series: [{
      name: "Devices",
      type: "bar",
      barWidth: "48%",
      data: [
        {
          value: trustExposureSummary.trustNodes,
          itemStyle: { color: "#56A6C9" }
        },
        {
          value: trustExposureSummary.directNodes,
          itemStyle: { color: "#E7A34B" }
        },
        {
          value: trustExposureSummary.totalExposureNodes,
          itemStyle: { color: "#E36F6B" }
        },
        {
          value: trustExposureSummary.multiHopNodes,
          itemStyle: { color: "#C17DAD" }
        }
      ],
      label: {
        show: true,
        position: "top",
        color: "#DCE2E8"
      },
      itemStyle: { borderRadius: [5, 5, 0, 0] }
    }]
  };

  const trustOption = {
    tooltip: { trigger: "axis" },
    grid: { left: 50, right: 20, top: 25, bottom: 55 },
    xAxis: {
      type: "category",
      data: trustDistribution.map(b => b.name),
      name: "Trust score (0–100)",
      nameLocation: "middle",
      nameGap: 32,
      axisLabel: { color: "#AAB3BD", rotate: 0 },
      axisLine: { lineStyle: { color: "#39434D" } }
    },
    yAxis: {
      type: "value",
      name: "Devices",
      minInterval: 1,
      axisLabel: { color: "#AAB3BD" },
      splitLine: { lineStyle: { color: "#2C353E" } }
    },
    series: [{
      type: "bar",
      barWidth: "55%",
      data: trustDistribution.map(b => b.count),
      itemStyle: { color: "#8BAFC0", borderRadius: [5, 5, 0, 0] },
      label: { show: true, position: "top", color: "#DCE2E8" }
    }]
  };

  const exposureOption = {
    tooltip: {
      trigger: "item",
      formatter: (params: any) =>
        `${params.data.name}<br/>Direct: ${number(params.value[0])}<br/>Multi-hop: ${number(params.value[1])}<br/>Total: ${number(params.value[2])}`
    },
    grid: { left: 65, right: 25, top: 25, bottom: 55 },
    xAxis: {
      type: "value",
      name: "Direct exposure (0–100)",
      min: 0,
      max: 100,
      nameLocation: "middle",
      nameGap: 35,
      axisLabel: { color: "#AAB3BD" },
      splitLine: { lineStyle: { color: "#2C353E" } }
    },
    yAxis: {
      type: "value",
      name: "Multi-hop exposure (0–100)",
      min: 0,
      max: 100,
      axisLabel: { color: "#AAB3BD" },
      splitLine: { lineStyle: { color: "#2C353E" } }
    },
    series: [{
      type: "scatter",
      data: exposurePoints,
      symbolSize: 12,
      emphasis: { focus: "self", scale: 1.5 }
    }]
  };

  const coverageOption = {
    series: [{
      type: "gauge",
      startAngle: 210,
      endAngle: -30,
      min: 0,
      max: 100,
      progress: {
        show: true,
        width: 13,
        itemStyle: { color: "#8BAFC0" }
      },
      axisLine: {
        lineStyle: { width: 13, color: [[1, "#303A45"]] }
      },
      axisTick: { show: false },
      splitLine: { show: false },
      axisLabel: { show: false },
      pointer: { show: false },
      anchor: { show: false },
      title: {
        show: true,
        offsetCenter: [0, "45%"],
        color: "#AAB3BD",
        fontSize: 12
      },
      detail: {
        valueAnimation: true,
        formatter: "{value}%",
        color: "#E2E8F0",
        fontSize: 25,
        offsetCenter: [0, "5%"]
      },
      data: [{
        value: Number(assessmentCoverage.toFixed(1)),
        name: "Assessment coverage"
      }]
    }]
  };

  
  // Only metrics that represent rates or scores on a 0–1 scale.
  // Count metrics, Brier score and MCC are intentionally excluded.
  const performanceMetrics = evaluationMetrics.filter(metric => {
    const key = normalizedKey(metric.label);

    return [
      "accuracy",
      "precision",
      "recall",
      "sensitivity",
      "specificity",
      "f1",
      "f1score",
      "rocauc",
      "aucroc",
      "prauc",
      "aucpr",
      "balancedaccuracy"
    ].includes(key);
  });

  const evaluationData = (evaluation ?? {}) as any;

const modelRows = useMemo(() => {
  const mainMetrics = evaluationData?.metrics;
  const comparisons = evaluationData?.modelComparisons;

  if (!mainMetrics) return [];

  const rows = [
    {
      name: "MATRIX-IoT",
      metrics: mainMetrics
    }
  ];

  if (comparisons && typeof comparisons === "object") {
    Object.entries(comparisons).forEach(([name, metrics]) => {
      rows.push({
        name,
        metrics: metrics as any
      });
    });
  }

  return rows;
}, [evaluation]);

const comparisonMetricKeys = [
  { key: "accuracy", label: "Accuracy" },
  { key: "precision", label: "Precision" },
  { key: "recall", label: "Recall" },
  { key: "f1Score", label: "F1-Score" }
];

const evaluationOption = {
  tooltip: {
    trigger: "axis",
    axisPointer: { type: "shadow" },
    formatter: (params: any[]) => {
      return params.map(item =>
        `${item.seriesName}: ${(Number(item.value) * 100).toFixed(2)}%`
      ).join("<br/>");
    }
  },
  legend: {
    textStyle: { color: "#AAB3BD" },
    top: 5
  },
  grid: {
    left: 65,
    right: 25,
    top: 65,
    bottom: 55,
    containLabel: true
  },
  xAxis: {
    type: "category",
    data: modelRows.map(model => model.name),
    axisLabel: {
      color: "#AAB3BD",
      interval: 0,
      rotate: 15
    },
    axisLine: {
      lineStyle: { color: "#39434D" }
    }
  },
  yAxis: {
    type: "value",
    min: 0,
    max: 1,
    interval: 0.1,
    axisLabel: {
      color: "#AAB3BD",
      formatter: (value: number) => `${(value * 100).toFixed(0)}%`
    },
    splitLine: {
      lineStyle: { color: "#2C353E" }
    }
  },
  series: comparisonMetricKeys.map(metric => ({
    name: metric.label,
    type: "bar",
    barMaxWidth: 24,
    data: modelRows.map(model => {
      const value = Number(model.metrics?.[metric.key]);
      return Number.isFinite(value) ? value : 0;
    })
  }))
};


  
  const rocOption = {
  tooltip: {
    trigger: "axis",
    axisPointer: { type: "shadow" },
    formatter: (params: any[]) =>
      params.map(item =>
        `${item.axisValue}: ${(Number(item.value) * 100).toFixed(2)}%`
      ).join("<br/>")
  },
  grid: {
    left: 65,
    right: 25,
    top: 35,
    bottom: 65,
    containLabel: true
  },
  xAxis: {
    type: "category",
    data: modelRows.map(model => model.name),
    axisLabel: {
      color: "#AAB3BD",
      interval: 0,
      rotate: 15
    },
    axisLine: {
      lineStyle: { color: "#39434D" }
    }
  },
  yAxis: {
    type: "value",
    min: 0,
    max: 1,
    interval: 0.1,
    name: "ROC-AUC",
    axisLabel: {
      color: "#AAB3BD",
      formatter: (value: number) => `${(value * 100).toFixed(0)}%`
    },
    splitLine: {
      lineStyle: { color: "#2C353E" }
    }
  },
  series: [{
    name: "ROC-AUC",
    type: "bar",
    barWidth: "45%",
    data: modelRows.map(model => {
      const value = Number(model.metrics?.rocAuc);
      return Number.isFinite(value) ? value : 0;
    }),
    label: {
      show: true,
      position: "top",
      color: "#DCE2E8",
      formatter: (params: any) =>
        `${(Number(params.value) * 100).toFixed(2)}%`
    }
  }]
};



  const classDistribution = Object.entries(
    datasetSummary?.classCounts ?? {}
  )
    .filter(([, count]) => count > 0)
    .sort((a, b) => b[1] - a[1]);

  const protocolDistribution = Object.entries(
    datasetSummary?.protocolCounts ?? {}
  )
    .filter(([, count]) => count > 0)
    .sort((a, b) => b[1] - a[1]);

  const trafficTypeDistribution = Object.entries(
    datasetSummary?.trafficTypeCounts ?? {}
  )
    .filter(([, count]) => count > 0)
    .sort((a, b) => b[1] - a[1]);

  const classTotal = classDistribution.reduce(
    (sum, [, count]) => sum + count,
    0
  );

  const protocolTotal = protocolDistribution.reduce(
    (sum, [, count]) => sum + count,
    0
  );

  const trafficTypeTotal = trafficTypeDistribution.reduce(
    (sum, [, count]) => sum + count,
    0
  );

  const makeDistributionOption = (
    entries: [string, number][],
    axisName: string
  ) => ({
    tooltip: {
      trigger: "axis",
      axisPointer: { type: "shadow" },
      formatter: (params: any[]) =>
        `${params[0].axisValue}<br/>Records: ${number(params[0].value)}`
    },
    grid: { left: 65, right: 25, top: 30, bottom: 85, containLabel: true },
    xAxis: {
      type: "category",
      data: entries.map(([name]) => pretty(name)),
      axisLabel: {
        color: "#AAB3BD",
        rotate: 0,
        interval: 0,
        width: 85,
        overflow: "break",
        lineHeight: 15
      },
      axisLine: { lineStyle: { color: "#39434D" } }
    },
    yAxis: {
      type: "value",
      name: axisName,
      minInterval: 1,
      axisLabel: { color: "#AAB3BD" },
      splitLine: { lineStyle: { color: "#2C353E" } }
    },
    series: [{
      type: "bar",
      data: entries.map(([, count]) => count),
      barMaxWidth: 48,
      itemStyle: { color: "#8BAFC0", borderRadius: [5, 5, 0, 0] },
      label: {
        show: true,
        position: "top",
        color: "#DCE2E8",
        formatter: (params: any) => number(params.value)
      }
    }]
  });

  const activityOption = {
    tooltip: {
      trigger: "item",
      formatter: (params: any) =>
        `${params.name}<br/>Records: ${number(params.value)}<br/>Share: ${params.percent.toFixed(2)}%`
    },
    legend: {
      bottom: 0,
      textStyle: { color: "#AAB3BD" }
    },
    series: [{
      type: "pie",
      radius: ["45%", "72%"],
      center: ["50%", "45%"],
      label: {
        color: "#DCE2E8",
        formatter: "{b}\n{d}%"
      },
      itemStyle: {
        borderColor: "#171E25",
        borderWidth: 3
      },
      data: classDistribution.map(([name, value]) => ({
        name: pretty(name),
        value,
        itemStyle: {
          color:
            normalizedKey(name).includes("scanning") ||
            normalizedKey(name).includes("attack") ||
            normalizedKey(name).includes("malicious")
              ? "#E36F6B"
              : "#48A879"
        }
      }))
    }]
  };

  const navItems: {
    id: Section;
    label: string;
    icon: typeof LayoutDashboard;
  }[] = [
    { id: "overview", label: "Overview", icon: LayoutDashboard },
    { id: "topology", label: "Network investigation", icon: Network },
    { id: "trust", label: "Trust & risk analytics", icon: Gauge },
    { id: "evaluation", label: "Model evaluation", icon: BarChart3 },
    { id: "dataset", label: "Dataset analysis", icon: Database },
    { id: "investigation", label: "Device investigation", icon: ShieldCheck }
  ];

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark"><Shield size={23} /></div>
          <div>
            <strong>MATRIX-IoT</strong>
            <span>Trust Intelligence Platform</span>
          </div>
        </div>

        <div className="side-label">WORKSPACE</div>

        <nav>
          {navItems.map(item => {
            const Icon = item.icon;

            return (
              <button
                key={item.id}
                className={`nav-item ${section === item.id ? "active" : ""}`}
                onClick={() => setSection(item.id)}
              >
                <Icon size={18} />
                <span>{item.label}</span>
                {section === item.id && <ChevronRight size={15} />}
              </button>
            );
          })}
        </nav>

        <div className="sidebar-bottom">
          <div className="connection-dot" />
          <div>
            <strong>Backend connection</strong>
            <span>localhost:8080</span>
          </div>
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div>
            <div className="eyebrow">IOT SECURITY / MATHEMATICAL ANALYTICS</div>
            <h1>{navItems.find(n => n.id === section)?.label}</h1>
          </div>

          <div className="top-actions">
            <span className="last-updated">
              {lastUpdated ? `Updated ${lastUpdated}` : "Connecting..."}
            </span>
            <button
              className="icon-button"
              onClick={refreshAll}
              title="Refresh data"
            >
              <RefreshCw
                size={17}
                className={loadingDevices || loadingRisk ? "spin" : ""}
              />
            </button>
          </div>
        </header>

        {error && (
          <div className="error-banner">
            <AlertTriangle size={17} />
            <span>Device API: {error}</span>
            <button onClick={loadDevices}>Retry</button>
          </div>
        )}

        {section === "overview" && (
          <>
            <div className="welcome-row">
              <div>
                <h2>Security posture overview</h2>
                <p>
                  Live inventory and mathematical risk analysis from the
                  MATRIX-IoT backend.
                </p>
              </div>
              <button
                className="primary-button"
                onClick={runRiskAnalysis}
                disabled={loadingRisk}
              >
                <Activity size={16} />
                {loadingRisk ? "Analyzing..." : "Run risk analysis"}
              </button>
            </div>

            <div className="stats-grid">
              <StatCard label="Registered devices" value={number(devices.length)} detail="Database inventory" icon={Cpu} />
              <StatCard label="Analyzed devices" value={number(risks.length)} detail="Latest risk assessments" icon={Activity} />
              <StatCard label="High exposure" value={number(riskCounts.High)} detail="Exposure score ≥ 70 / 100" icon={ShieldAlert} />
              <StatCard label="Assessment coverage" value={`${assessmentCoverage.toFixed(1)}%`} detail="Assessed registered devices" icon={CheckCircle2} />
            </div>

            {riskError && <div className="inline-error">{riskError}</div>}

            <div className="content-grid two-columns">
              <Panel
                title="Risk category trend"
                subtitle="High, moderate and low risk assessment counts by assessment date"
              >
                {riskCategoryTrend.length ? (
                  <ReactECharts
                    option={overviewRiskTrendOption}
                    style={{ height: 340 }}
                    notMerge
                    lazyUpdate
                  />
                ) : (
                  <div className="empty-state">
                    No timestamped risk assessments are available for the trend.
                  </div>
                )}
              </Panel>

              <Panel
                title="Exposure level distribution"
                subtitle="Risk categories from the latest analysis"
              >
                {risks.length ? (
                  <ReactECharts option={riskOption} style={{ height: 320 }} notMerge />
                ) : (
                  <div className="empty-state">
                    Run risk analysis to populate this chart.
                  </div>
                )}
              </Panel>
            </div>

            <Panel
              title="Flagged-risk devices"
              subtitle="Moderate- and high-risk devices ordered by latest assessment time"
            >
              <FlaggedRiskTable
                risks={risks.filter(r =>
                  ["High", "Moderate"].includes(riskLevel(r.exposureScore))
                )}
                onSelect={id => {
                  setSelectedId(id);
                  setSection("investigation");
                }}
              />
            </Panel>
          </>
        )}

        {/* Network investigation is intentionally unchanged. */}
        {section === "topology" && (
          <NetworkAnalysis devices={devices} risks={risks} />
        )}

        {section === "trust" && (
          <>
            <div className="welcome-row">
              <div>
                <h2>Mathematical trust and exposure analytics</h2>
                <p>
                  Device-level risk, trust distribution and contributing-device
                  relationships.
                </p>
              </div>
              <button
                className="primary-button"
                onClick={runRiskAnalysis}
                disabled={loadingRisk}
              >
                <Activity size={16} />
                {loadingRisk ? "Analyzing..." : "Recalculate risk"}
              </button>
            </div>

            {riskError && <div className="inline-error">{riskError}</div>}

            <div className="stats-grid">
              <StatCard
                label="Assessed devices"
                value={number(risks.length)}
                detail="Returned risk assessments"
                icon={Gauge}
              />
              <StatCard
                label="Mean trust score"
                value={meanTrustScore === null ? "—" : number(meanTrustScore)}
                detail="Average available trust score"
                icon={ShieldCheck}
              />
              <StatCard
                label="High exposure"
                value={number(riskCounts.High)}
                detail="Exposure score ≥ 70 / 100"
                icon={ShieldAlert}
              />
              <StatCard
                label="Connected contributors"
                value={number(riskNetwork.links)}
                detail="Contributing-device relationships"
                icon={Network}
              />
            </div>

            <Panel
              title="Trust and exposure summary"
              subtitle="Number of devices with trust, direct exposure, total exposure and multi-hop exposure"
            >
              {/* The four repeated StatCards were removed; the chart already displays these counts. */}
              {risks.length ? (
                <ReactECharts
                  option={trustExposureSummaryOption}
                  style={{ height: 340 }}
                  notMerge
                  lazyUpdate
                />
              ) : (
                <div className="empty-state">
                  Run risk analysis to display trust and exposure results.
                </div>
              )}
            </Panel>

            <div className="content-grid two-columns">
              <Panel
                title="Trust score distribution"
                subtitle="Number of assessed devices in each trust-score interval"
              >
                {validTrustScores.length ? (
                  <ReactECharts option={trustOption} style={{ height: 340 }} notMerge />
                ) : (
                  <div className="empty-state">No trust scores are available.</div>
                )}
              </Panel>

              <Panel
                title="Direct vs multi-hop exposure"
                subtitle="Each point represents one device assessment"
              >
                {exposurePoints.length ? (
                  <ReactECharts option={exposureOption} style={{ height: 340 }} notMerge />
                ) : (
                  <div className="empty-state">
                    No direct and multi-hop exposure pairs are available.
                  </div>
                )}
              </Panel>
            </div>
          </>
        )}

        {section === "evaluation" && (
          <>
            <div className="welcome-row">
              <div>
                <h2>Model evaluation</h2>
                <p>
                  Performance metrics returned by the ToN-IoT network dataset
                  evaluation.
                </p>
              </div>
              <button
                className="primary-button"
                onClick={runEvaluation}
                disabled={loadingEvaluation}
              >
                <BarChart3 size={16} />
                {loadingEvaluation ? "Running evaluation..." : "Run model evaluation"}
              </button>
            </div>

            {evaluationError && (
              <div className="inline-error">{evaluationError}</div>
            )}

            {evaluation ? (
              <>
                <div className="stats-grid">
                  {performanceMetrics.slice(0, 4).map(metric => (
                    <StatCard
                      key={metric.label}
                      label={pretty(metric.label)}
                      value={percent(metric.value)}
                      detail="Returned evaluation metric"
                      icon={Gauge}
                    />
                  ))}
                </div>

                
               
<Panel
  title="Model Performance Comparison"
  subtitle="Comparison of MATRIX-IoT against three baseline models"
>
  {modelRows.length > 0 ? (
    <ReactECharts
      option={evaluationOption}
      style={{ height: 420 }}
      notMerge
      lazyUpdate
    />
  ) : (
    <div className="empty-state">
      No model evaluation metrics are available.
    </div>
  )}
</Panel>

<Panel
  title="ROC-AUC Comparison"
  subtitle="Area under the ROC curve across all four evaluated models"
>
  {modelRows.length > 0 ? (
    <ReactECharts
      option={rocOption}
      style={{ height: 390 }}
      notMerge
      lazyUpdate
    />
  ) : (
    <div className="empty-state">
      ROC-AUC results are not available.
    </div>
  )}
</Panel>



                <Panel
                  title="Low-risk vs high-risk devices"
                  subtitle={
                    evaluationClassCounts
                      ? "Class counts returned by the model evaluation response"
                      : "Latest backend risk assessments; these are not ground-truth evaluation labels"
                  }
                >
                  {(displayedRiskClassCounts.low +
                    displayedRiskClassCounts.high) > 0 ? (
                    <ReactECharts
                      option={{
                        tooltip: {
                          trigger: "item",
                          formatter: (params: any) =>
                            `${params.name}: ${params.value} devices (${params.percent}%)`
                        },
                        legend: {
                          bottom: 0,
                          textStyle: { color: "#AAB3BD" }
                        },
                        series: [{
                          type: "pie",
                          radius: ["52%", "76%"],
                          center: ["50%", "45%"],
                          label: {
                            color: "#DCE2E8",
                            formatter: "{b}\n{d}%"
                          },
                          itemStyle: {
                            borderColor: "#171E25",
                            borderWidth: 3
                          },
                          data: [
                            {
                              name: "Low risk",
                              value: displayedRiskClassCounts.low,
                              itemStyle: { color: "#48A879" }
                            },
                            {
                              name: "High risk",
                              value: displayedRiskClassCounts.high,
                              itemStyle: { color: "#E36F6B" }
                            }
                          ]
                        }]
                      }}
                      style={{ height: 330 }}
                      notMerge
                    />
                  ) : (
                    <div className="empty-state">
                      No low-risk or high-risk assessments are available yet.
                      Run risk analysis to populate this chart.
                    </div>
                  )}
                </Panel>


                <Panel
                  title="Complete evaluation response"
                  subtitle="Original response from the backend for verification"
                >
                  <pre className="json-output">
                    {JSON.stringify(evaluation, null, 2)}
                  </pre>
                </Panel>
              </>
            ) : (
              <div className="empty-large">
                <BarChart3 size={34} />
                <h3>No evaluation loaded</h3>
                <p>Run the evaluation to retrieve the model performance metrics.</p>
              </div>
            )}
          </>
        )}

        {section === "dataset" && (
          <>
            <div className="welcome-row">
              <div>
                <h2>Dataset analysis</h2>
                <p>
                  Dataset scale, traffic classification, protocol and traffic
                  type distributions.
                </p>
              </div>
              <button className="secondary-button" onClick={loadDatasetSummary}>
                <RefreshCw size={15} />
                Refresh dataset information
              </button>
            </div>

            {datasetError && (
              <div className="inline-error">{datasetError}</div>
            )}

            <div className="stats-grid">
              <StatCard
                label="Dataset records"
                value={number(datasetSummary?.totalRecords)}
                detail="Network-flow records in supplied extract"
                icon={Database}
              />
              <StatCard
                label="Unique source IPs"
                value={number(datasetSummary?.sourceDevices)}
                detail="Observed source endpoints"
                icon={Network}
              />
              <StatCard
                label="Unique destination IPs"
                value={number(datasetSummary?.destinationDevices)}
                detail="Observed destination endpoints"
                icon={Activity}
              />
              <StatCard
                label="Traffic classes"
                value={number(
                  datasetSummary?.classes ??
                  (Object.keys(datasetSummary?.classCounts ?? {}).length || null)
                )}
                detail="Distinct dataset labels"
                icon={ShieldCheck}
              />
            </div>

            <div className="stats-grid">
              <StatCard
                label="Protocols"
                value={number(
                  datasetSummary?.protocols ??
                  (Object.keys(datasetSummary?.protocolCounts ?? {}).length || null)
                )}
                detail="Distinct network protocols"
                icon={Network}
              />
              <StatCard
                label="Dataset file size"
                value={datasetSummary?.datasetSize ?? "Not recorded"}
                detail="From dataset summary metadata"
                icon={Database}
              />
              <StatCard
                label="Registered devices"
                value={number(devices.length)}
                detail="Current backend inventory"
                icon={Cpu}
              />
              <StatCard
                label="Risk assessments"
                value={number(risks.length)}
                detail="Latest backend analysis"
                icon={Gauge}
              />
            </div>

            <div className="content-grid two-columns">
              <Panel
                title="Traffic classification distribution"
                subtitle="Actual traffic labels from the dataset summary"
              >
                {classDistribution.length ? (
                  <ReactECharts
                    option={activityOption}
                    style={{ height: 340 }}
                    notMerge
                  />
                ) : (
                  <div className="empty-state">
                    Traffic-class count data is unavailable in the loaded
                    dataset summary. The summary needs the actual aggregated
                    counts from the dataset label column.
                  </div>
                )}

                {classTotal > 0 && (
                  <p className="muted" style={{ marginTop: 8 }}>
                    Total classified records: {number(classTotal)}
                  </p>
                )}
              </Panel>

              <Panel
                title="Risk assessment coverage"
                subtitle="Share of registered devices with a matching risk assessment"
              >
                {devices.length ? (
                  <ReactECharts
                    option={coverageOption}
                    style={{ height: 340 }}
                    notMerge
                  />
                ) : (
                  <div className="empty-state">
                    No devices available to calculate coverage.
                  </div>
                )}
              </Panel>
            </div>

            <div className="content-grid two-columns">
              <Panel
                title="Protocol distribution"
                subtitle="Network protocols identified in the dataset"
              >
                {protocolDistribution.length ? (
                  <>
                    <ReactECharts
                      option={makeDistributionOption(
                        protocolDistribution,
                        "Records"
                      )}
                      style={{ height: 340 }}
                      notMerge
                    />
                    <p className="muted">
                      Total protocol records: {number(protocolTotal)}
                    </p>
                  </>
                ) : (
                  <div className="empty-state">
                    Protocol count data is unavailable in the loaded summary.
                    The summary needs actual aggregated counts from the proto
                    column.
                  </div>
                )}
              </Panel>

              
            </div>

            <Panel
              title="Dataset interpretation"
              subtitle="What the imported network-flow data can and cannot establish"
            >
              <div className="detail-stack">
                <Detail
                  label="Dataset records"
                  value={number(datasetSummary?.totalRecords)}
                />
                <Detail
                  label="Unique source endpoints"
                  value={number(datasetSummary?.sourceDevices)}
                />
                <Detail
                  label="Unique destination endpoints"
                  value={number(datasetSummary?.destinationDevices)}
                />
                <Detail
                  label="Available traffic labels"
                  value={
                    classDistribution.map(([name]) => pretty(name)).join(", ") ||
                    "Not available"
                  }
                />
                <Detail
                  label="Available protocols"
                  value={
                    protocolDistribution.map(([name]) => pretty(name)).join(", ") ||
                    "Not available"
                  }
                />
                <Detail
                  label="Available traffic types"
                  value={
                    trafficTypeDistribution.map(([name]) => pretty(name)).join(", ") ||
                    "Not available"
                  }
                />
                <Detail
                  label="Physical IoT hardware types"
                  value="Not provided in the network-flow dataset"
                />
              </div>
            </Panel>
          </>
        )}

        {section === "investigation" && (
          <>
            <div className="welcome-row">
              <div>
                <h2>Individual device investigation</h2>
                <p>
                  Search the inventory and inspect a device's available evidence.
                </p>
              </div>
              <button
                className="secondary-button"
                onClick={runRiskAnalysis}
                disabled={loadingRisk}
              >
                <RefreshCw size={15} />
                {loadingRisk ? "Analyzing..." : "Refresh risk"}
              </button>
            </div>

            <DevicePicker
              devices={filteredDevices}
              search={search}
              setSearch={setSearch}
              selectedId={selectedId}
              setSelectedId={setSelectedId}
              loading={loadingDevices}
            />

            {selectedDevice ? (
              <div className="content-grid two-columns">
                <Panel
                  title="Device profile"
                  subtitle="Information stored in the devices table"
                >
                  <DeviceDetails
                    device={selectedDevice}
                    risk={selectedRisk}
                  />
                </Panel>

                <Panel
                  title="Risk assessment"
                  subtitle="Latest returned assessment for this device"
                >
                  {selectedRisk ? (
                    <div className="detail-stack">
                      <Detail label="Trust score" value={number(selectedRisk.trustScore)} />
                      <Detail label="Trust available" value={String(selectedRisk.trustAvailable ?? "—")} />
                      <Detail label="Direct exposure" value={number(selectedRisk.directExposure)} />
                      <Detail label="Multi-hop exposure" value={number(selectedRisk.multiHopExposure)} />
                      <Detail label="Total exposure" value={number(selectedRisk.exposureScore)} />
                      <Detail label="Analysis depth" value={number(selectedRisk.analysisDepth)} />
                      <Detail label="Risk level" value={riskLevel(selectedRisk.exposureScore)} />
                      <Detail label="Assessed at" value={selectedRisk.assessedAt || "—"} />

                      <div className="explanation">
                        {selectedRisk.explanation || "No explanation returned."}
                      </div>

                      <div>
                        <h4>Contributing devices</h4>
                        {selectedRisk.contributingDevices?.length ? (
                          selectedRisk.contributingDevices.map(x => (
                            <div className="contributor" key={x}>{x}</div>
                          ))
                        ) : (
                          <p className="muted">
                            No contributing devices returned.
                          </p>
                        )}
                      </div>
                    </div>
                  ) : (
                    <div className="empty-state">
                      No risk assessment found for this device. Run risk
                      analysis to retrieve one.
                    </div>
                  )}
                </Panel>
              </div>
            ) : (
              <div className="empty-state">
                Select a device from the inventory.
              </div>
            )}
          </>
        )}

        <footer className="footer">
          <span>MATRIX-IoT · Mathematical Trust Engine for IoT Devices</span>
          <span>Data source: local Spring Boot API</span>
        </footer>
      </main>
    </div>
  );
} 