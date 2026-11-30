
import React, { useCallback, useEffect, useMemo, useRef, useState } from "react";

type Device = {
  id: string | number;
  externalDeviceId?: string;
  deviceName?: string;
  deviceType?: string;
  manufacturer?: string;
  ipAddress?: string;
  macAddress?: string;
  networkZone?: string;
  status?: string;
};

type Risk = {
  deviceId?: string | number;
  externalDeviceId?: string;
  trustScore?: number;
  trustAvailable?: boolean;
  directExposure?: number;
  multiHopExposure?: number;
  exposureScore?: number;
  analysisDepth?: number;
  contributingDevices?: string[] | number[];
  assessedAt?: string;
  explanation?: string;
};

type NetworkAnalysisProps = {
  devices: Device[];
  risks: Risk[];
};

type RiskLevel = "Low" | "Moderate" | "High" | "Unknown";

type GraphNode = {
  id: string;
  label: string;
  ip: string;
  device?: Device;
  risk?: Risk;
  riskScore: number | null;
  trustScore: number | null;
  directExposure: number | null;
  multiHopExposure: number | null;
  level: RiskLevel;
};

type GraphEdge = {
  source: string;
  target: string;
  protocol?: string;
  flowCount?: number;
  bytes?: number;
};

type GraphData = {
  nodes: GraphNode[];
  edges: GraphEdge[];
};

type PositionedNode = GraphNode & {
  x: number;
  y: number;
};

const EDGE_FILE = "/matrix-data/network-edges.csv";

const COLORS: Record<RiskLevel, string> = {
  Low: "#22c55e",
  Moderate: "#f59e0b",
  High: "#ef4444",
  Unknown: "#64748b",
};

const normalise = (value: unknown) =>
  String(value ?? "").trim().toLowerCase().replace(/[^a-z0-9]/g, "");

const clean = (value: unknown) => String(value ?? "").trim();

const toNumber = (value: unknown): number | null => {
  if (value === null || value === undefined || value === "") return null;
  const n = Number(value);
  if (!Number.isFinite(n)) return null;
  return n;
};

const toPercent = (value: number | null): number | null => {
  if (value === null) return null;
  return value >= 0 && value <= 1 ? value * 100 : value;
};

const riskLevelFromScore = (score: number | null): RiskLevel => {
  if (score === null) return "Unknown";
  if (score >= 67) return "High";
  if (score >= 34) return "Moderate";
  return "Low";
};

const getRiskScore = (risk?: Risk): number | null => {
  if (!risk) return null;

  const trust = toPercent(toNumber(risk.trustScore));
  const direct = toPercent(toNumber(risk.directExposure));
  const multi = toPercent(toNumber(risk.multiHopExposure));
  const exposure = toPercent(toNumber(risk.exposureScore));

  const candidates = [
    trust === null ? null : 100 - trust,
    direct,
    multi,
    exposure,
  ].filter((v): v is number => v !== null && Number.isFinite(v));

  return candidates.length ? Math.max(...candidates) : null;
};

const parseCSVLine = (line: string): string[] => {
  const result: string[] = [];
  let current = "";
  let quoted = false;

  for (let i = 0; i < line.length; i++) {
    const char = line[i];

    if (char === '"') {
      if (quoted && line[i + 1] === '"') {
        current += '"';
        i++;
      } else {
        quoted = !quoted;
      }
    } else if (char === "," && !quoted) {
      result.push(current.trim());
      current = "";
    } else {
      current += char;
    }
  }

  result.push(current.trim());
  return result;
};

const parseCSV = (content: string): Record<string, string>[] => {
  const lines = content
    .replace(/^\uFEFF/, "")
    .split(/\r?\n/)
    .filter((line) => line.trim().length > 0);

  if (lines.length < 2) return [];

  const headers = parseCSVLine(lines[0]).map(normalise);

  return lines.slice(1).map((line) => {
    const values = parseCSVLine(line);
    const row: Record<string, string> = {};

    headers.forEach((header, index) => {
      row[header] = values[index] ?? "";
    });

    return row;
  });
};

const firstValue = (
  row: Record<string, string>,
  names: string[]
): string => {
  for (const name of names) {
    const value = row[normalise(name)];
    if (value !== undefined && value !== "") return value;
  }
  return "";
};

const makeRiskMap = (risks: Risk[]) => {
  const map = new Map<string, Risk>();

  risks.forEach((risk) => {
    if (risk.deviceId !== undefined && risk.deviceId !== null) {
      map.set(clean(risk.deviceId), risk);
    }

    if (risk.externalDeviceId) {
      map.set(clean(risk.externalDeviceId), risk);
    }
  });

  return map;
};

const buildGraph = (
  devices: Device[],
  risks: Risk[],
  rows: Record<string, string>[]
): GraphData => {
  const riskMap = makeRiskMap(risks);
  const nodeMap = new Map<string, GraphNode>();
  const edgeMap = new Map<string, GraphEdge>();
  const deviceByIp = new Map<string, Device>();

  const addNode = (
    key: string,
    device?: Device,
    ipOverride?: string
  ) => {
    const id = clean(key);
    if (!id) return;

    const ip =
      ipOverride ||
      clean(device?.ipAddress) ||
      (id.includes(".") ? id : "");

    const risk =
      riskMap.get(clean(device?.id)) ||
      riskMap.get(clean(device?.externalDeviceId)) ||
      riskMap.get(id);

    const score = getRiskScore(risk);

    const existing = nodeMap.get(id);

    if (existing) {
      if (device && !existing.device) existing.device = device;
      if (risk && !existing.risk) existing.risk = risk;
      if (score !== null) {
        existing.riskScore = score;
        existing.level = riskLevelFromScore(score);
      }
      if (ip) existing.ip = ip;
      return;
    }

    nodeMap.set(id, {
      id,
      label:
        clean(device?.deviceName) ||
        clean(device?.externalDeviceId) ||
        ip ||
        id,
      ip,
      device,
      risk,
      riskScore: score,
      trustScore:
        risk?.trustScore !== undefined
          ? toPercent(toNumber(risk.trustScore))
          : null,
      directExposure:
        risk?.directExposure !== undefined
          ? toPercent(toNumber(risk.directExposure))
          : null,
      multiHopExposure:
        risk?.multiHopExposure !== undefined
          ? toPercent(toNumber(risk.multiHopExposure))
          : null,
      level: riskLevelFromScore(score),
    });
  };

  devices.forEach((device) => {
    const key = clean(device.ipAddress) || clean(device.externalDeviceId) || clean(device.id);
    addNode(key, device, clean(device.ipAddress));

    if (device.ipAddress) {
      deviceByIp.set(clean(device.ipAddress), device);
    }
  });

  risks.forEach((risk) => {
    const key = clean(risk.externalDeviceId) || clean(risk.deviceId);
    if (key) addNode(key);
  });

  rows.forEach((row) => {
    const source = firstValue(row, [
      "src_ip",
      "source_ip",
      "sourceIp",
      "src",
      "source",
      "source_address",
      "src_addr",
    ]);

    const target = firstValue(row, [
      "dst_ip",
      "destination_ip",
      "destinationIp",
      "dst",
      "destination",
      "destination_address",
      "dst_addr",
    ]);

    if (!source || !target || source === target) return;

    const sourceDevice = deviceByIp.get(source);
    const targetDevice = deviceByIp.get(target);

    addNode(source, sourceDevice, source);
    addNode(target, targetDevice, target);

    const key = `${source}__${target}`;

    if (!edgeMap.has(key)) {
      edgeMap.set(key, {
        source,
        target,
        protocol: firstValue(row, ["proto", "protocol"]),
        flowCount: toNumber(
          firstValue(row, ["flow_count", "flows", "count"])
        ) ?? undefined,
        bytes: toNumber(firstValue(row, ["bytes", "total_bytes"])) ?? undefined,
      });
    }
  });

  return {
    nodes: Array.from(nodeMap.values()),
    edges: Array.from(edgeMap.values()),
  };
};

const formatScore = (value: number | null) =>
  value === null ? "N/A" : `${value.toFixed(2)}%`;

const NetworkAnalysis: React.FC<NetworkAnalysisProps> = ({
  devices = [],
  risks = [],
}) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const graphAreaRef = useRef<HTMLDivElement | null>(null);

  const [edgeRows, setEdgeRows] = useState<Record<string, string>[]>([]);
  const [loadingEdges, setLoadingEdges] = useState(true);
  const [edgeError, setEdgeError] = useState("");

  const [selectedId, setSelectedId] = useState<string>("");
  const [riskFilter, setRiskFilter] = useState<
    "All" | "High" | "Moderate" | "Low"
  >("All");

  const [search, setSearch] = useState("");
  const [zoom, setZoom] = useState(1);
  const [canvasSize, setCanvasSize] = useState({ width: 900, height: 540 });

  useEffect(() => {
    let active = true;

    const loadEdges = async () => {
      setLoadingEdges(true);
      setEdgeError("");

      try {
        const response = await fetch(EDGE_FILE);

        if (!response.ok) {
          throw new Error(`Could not load ${EDGE_FILE} (${response.status})`);
        }

        const csv = await response.text();

        if (!active) return;

        setEdgeRows(parseCSV(csv));
      } catch (error) {
        if (!active) return;
        setEdgeRows([]);
        setEdgeError(
          error instanceof Error ? error.message : "Unable to load network edges."
        );
      } finally {
        if (active) setLoadingEdges(false);
      }
    };

    loadEdges();

    return () => {
      active = false;
    };
  }, []);

  const graph = useMemo(
    () => buildGraph(devices, risks, edgeRows),
    [devices, risks, edgeRows]
  );

  const nodeMap = useMemo(() => {
    const map = new Map<string, GraphNode>();
    graph.nodes.forEach((node) => map.set(node.id, node));
    return map;
  }, [graph.nodes]);

  const adjacency = useMemo(() => {
    const map = new Map<string, Set<string>>();

    graph.nodes.forEach((node) => map.set(node.id, new Set()));

    graph.edges.forEach((edge) => {
      if (!map.has(edge.source)) map.set(edge.source, new Set());
      if (!map.has(edge.target)) map.set(edge.target, new Set());

      // Treat communication as a relationship for neighbourhood inspection.
      // The original edge direction is retained in the graph edge itself.
      map.get(edge.source)!.add(edge.target);
      map.get(edge.target)!.add(edge.source);
    });

    return map;
  }, [graph]);

  const selectedNode = selectedId ? nodeMap.get(selectedId) : undefined;

  const neighbourhood = useMemo(() => {
    const distances = new Map<string, number>();

    if (!selectedId || !adjacency.has(selectedId)) return distances;

    distances.set(selectedId, 0);

    const queue = [selectedId];

    while (queue.length) {
      const current = queue.shift()!;
      const depth = distances.get(current) ?? 0;

      if (depth >= 3) continue;

      const neighbours = adjacency.get(current);

      neighbours?.forEach((next) => {
        if (!distances.has(next)) {
          distances.set(next, depth + 1);
          queue.push(next);
        }
      });
    }

    return distances;
  }, [selectedId, adjacency]);

  const directNodes = useMemo(
    () =>
      Array.from(neighbourhood.entries())
        .filter(([, depth]) => depth === 1)
        .map(([id]) => id),
    [neighbourhood]
  );

  const multiHopNodes = useMemo(
    () =>
      Array.from(neighbourhood.entries())
        .filter(([, depth]) => depth > 1)
        .map(([id]) => id),
    [neighbourhood]
  );

  const filteredRanking = useMemo(() => {
    const query = search.trim().toLowerCase();

    return graph.nodes
      .filter((node) => {
        if (riskFilter !== "All" && node.level !== riskFilter) return false;

        if (!query) return true;

        return (
          node.label.toLowerCase().includes(query) ||
          node.ip.toLowerCase().includes(query) ||
          node.id.toLowerCase().includes(query)
        );
      })
      .filter((node) => node.level !== "Unknown")
      .sort((a, b) => (b.riskScore ?? -1) - (a.riskScore ?? -1));
  }, [graph.nodes, riskFilter, search]);

  const counts = useMemo(() => {
    return graph.nodes.reduce(
      (acc, node) => {
        acc.total++;
        acc[node.level]++;
        return acc;
      },
      {
        total: 0,
        Low: 0,
        Moderate: 0,
        High: 0,
        Unknown: 0,
      }
    );
  }, [graph.nodes]);

  const positionedNodes = useMemo<PositionedNode[]>(() => {
    const width = canvasSize.width;
    const height = canvasSize.height;

    const groups: RiskLevel[] = ["Low", "Moderate", "High", "Unknown"];

    const grouped = new Map<RiskLevel, GraphNode[]>();
    groups.forEach((level) => grouped.set(level, []));

    graph.nodes.forEach((node) => {
      grouped.get(node.level)!.push(node);
    });

    const centers: Record<RiskLevel, number> = {
      Low: width * 0.17,
      Moderate: width * 0.43,
      High: width * 0.69,
      Unknown: width * 0.91,
    };

    const result: PositionedNode[] = [];

    groups.forEach((level) => {
      const nodes = grouped.get(level)!;
      const count = nodes.length;

      nodes.forEach((node, index) => {
        const angle = index * 2.399963229728653;
        const ring = Math.sqrt(index + 1);
        const spreadX = Math.min(width * 0.105, 14 + ring * 4.8);
        const spreadY = Math.min(height * 0.42, 12 + ring * 5.2);

        const x =
          centers[level] +
          Math.cos(angle) * spreadX +
          ((index % 7) - 3) * 2;

        const y =
          height / 2 +
          Math.sin(angle) * spreadY +
          ((index % 5) - 2) * 2;

        result.push({
          ...node,
          x: Math.max(12, Math.min(width - 12, x)),
          y: Math.max(12, Math.min(height - 12, y)),
        });
      });
    });

    return result;
  }, [graph.nodes, canvasSize]);

  const positionedMap = useMemo(() => {
    const map = new Map<string, PositionedNode>();
    positionedNodes.forEach((node) => map.set(node.id, node));
    return map;
  }, [positionedNodes]);

  useEffect(() => {
    const element = graphAreaRef.current;
    if (!element) return;

    const updateSize = () => {
      const rect = element.getBoundingClientRect();
      setCanvasSize({
        width: Math.max(400, rect.width),
        height: Math.max(420, rect.height),
      });
    };

    updateSize();

    const observer = new ResizeObserver(updateSize);
    observer.observe(element);

    return () => observer.disconnect();
  }, []);

  useEffect(() => {
    if (!selectedId && graph.nodes.length) {
      const firstRisky = [...graph.nodes]
        .filter((node) => node.level !== "Unknown")
        .sort((a, b) => (b.riskScore ?? -1) - (a.riskScore ?? -1))[0];

      setSelectedId(firstRisky?.id ?? graph.nodes[0].id);
    }
  }, [graph.nodes, selectedId]);

  const drawGraph = useCallback(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const ctx = canvas.getContext("2d");
    if (!ctx) return;

    const { width, height } = canvasSize;
    const dpr = window.devicePixelRatio || 1;

    canvas.width = width * dpr;
    canvas.height = height * dpr;
    canvas.style.width = `${width}px`;
    canvas.style.height = `${height}px`;

    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, width, height);

    ctx.fillStyle = "#0b1220";
    ctx.fillRect(0, 0, width, height);

    // Subtle graph grid.
    ctx.strokeStyle = "rgba(148,163,184,0.055)";
    ctx.lineWidth = 1;

    for (let x = 0; x < width; x += 35) {
      ctx.beginPath();
      ctx.moveTo(x, 0);
      ctx.lineTo(x, height);
      ctx.stroke();
    }

    for (let y = 0; y < height; y += 35) {
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(width, y);
      ctx.stroke();
    }

    ctx.save();
    ctx.translate(width / 2, height / 2);
    ctx.scale(zoom, zoom);
    ctx.translate(-width / 2, -height / 2);

    const selected = selectedId;

    // Draw all real network edges, not just selected-device edges.
    graph.edges.forEach((edge) => {
      const source = positionedMap.get(edge.source);
      const target = positionedMap.get(edge.target);

      if (!source || !target) return;

      const related =
        selected &&
        (edge.source === selected || edge.target === selected);

      ctx.beginPath();
      ctx.moveTo(source.x, source.y);
      ctx.lineTo(target.x, target.y);

      ctx.strokeStyle = related
        ? "rgba(56,189,248,0.85)"
        : "rgba(100,116,139,0.16)";

      ctx.lineWidth = related ? 1.8 : 0.65;
      ctx.stroke();
    });

    // Draw nodes.
    positionedNodes.forEach((node) => {
      const isSelected = node.id === selected;
      const depth = neighbourhood.get(node.id);
      const isDirect = depth === 1;
      const isMultiHop = depth !== undefined && depth > 1;

      const radius = isSelected ? 8 : isDirect ? 5.5 : isMultiHop ? 4.5 : 3.2;

      if (isSelected || isDirect || isMultiHop) {
        ctx.beginPath();
        ctx.arc(node.x, node.y, radius + 4, 0, Math.PI * 2);
        ctx.fillStyle = isSelected
          ? "rgba(56,189,248,0.18)"
          : "rgba(148,163,184,0.08)";
        ctx.fill();
      }

      ctx.beginPath();
      ctx.arc(node.x, node.y, radius, 0, Math.PI * 2);
      ctx.fillStyle = COLORS[node.level];
      ctx.fill();

      ctx.lineWidth = isSelected ? 2.2 : 0.8;
      ctx.strokeStyle = isSelected ? "#e0f2fe" : "rgba(255,255,255,0.45)";
      ctx.stroke();

      if (isSelected) {
        ctx.font = "bold 12px Arial";
        ctx.fillStyle = "#f8fafc";
        ctx.fillText(node.label.slice(0, 24), node.x + 12, node.y - 10);
      }
    });

    ctx.restore();
  }, [
    canvasSize,
    graph.edges,
    positionedMap,
    positionedNodes,
    selectedId,
    neighbourhood,
    zoom,
  ]);

  useEffect(() => {
    drawGraph();
  }, [drawGraph]);

  const handleCanvasClick = (event: React.MouseEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const rect = canvas.getBoundingClientRect();

    const rawX = (event.clientX - rect.left - canvasSize.width / 2) / zoom +
      canvasSize.width / 2;
    const rawY = (event.clientY - rect.top - canvasSize.height / 2) / zoom +
      canvasSize.height / 2;

    let closest: PositionedNode | undefined;
    let closestDistance = Infinity;

    positionedNodes.forEach((node) => {
      const distance = Math.hypot(node.x - rawX, node.y - rawY);

      if (distance < closestDistance) {
        closestDistance = distance;
        closest = node;
      }
    });

    if (closest && closestDistance < 16) {
      setSelectedId(closest.id);
    }
  };

  const selectNode = (id: string) => {
    setSelectedId(id);
  };

  const connectedDevices = useMemo(() => {
    return directNodes
      .map((id) => nodeMap.get(id))
      .filter((node): node is GraphNode => Boolean(node))
      .sort((a, b) => (b.riskScore ?? -1) - (a.riskScore ?? -1));
  }, [directNodes, nodeMap]);

  const selectedRisk = selectedNode?.risk;

  const metric = (
    label: string,
    value: string,
    color?: string
  ) => (
    <div className="na-metric" key={label}>
      <span>{label}</span>
      <strong style={{ color: color || "#e2e8f0" }}>{value}</strong>
    </div>
  );

  return (
    <section className="na-root">
      <style>{`
        .na-root {
          color: #e2e8f0;
          width: 100%;
          display: flex;
          flex-direction: column;
          gap: 18px;
          font-family: Inter, system-ui, sans-serif;
        }
        .na-root * { box-sizing: border-box; }
        .na-heading {
          display:flex; justify-content:space-between; align-items:flex-start;
          flex-wrap:wrap; gap:12px;
        }
        .na-heading h2 { margin:0; font-size:20px; color:#f8fafc; }
        .na-subtitle { margin:6px 0 0; color:#94a3b8; font-size:12px; }
        .na-stats {
          display:grid; grid-template-columns:repeat(5,minmax(0,1fr)); gap:10px;
        }
        .na-stat {
          background:#111c2d; border:1px solid #263449; border-radius:11px;
          padding:13px 14px; min-width:0;
        }
        .na-stat span { display:block; color:#94a3b8; font-size:11px; }
        .na-stat strong { display:block; margin-top:7px; font-size:21px; }
        .na-layout {
          display:grid; grid-template-columns:minmax(0,1fr) 310px; gap:14px;
          align-items:stretch;
        }
        .na-panel {
          background:#0f1726; border:1px solid #263449; border-radius:13px;
          overflow:hidden; min-width:0;
        }
        .na-panel-head {
          padding:14px 16px; border-bottom:1px solid #263449;
          display:flex; justify-content:space-between; align-items:center;
          gap:10px; flex-wrap:wrap;
        }
        .na-panel-head h3 { margin:0; color:#f8fafc; font-size:14px; }
        .na-legend { display:flex; gap:12px; flex-wrap:wrap; }
        .na-legend-item { display:flex; align-items:center; gap:6px; font-size:11px; color:#cbd5e1; }
        .na-dot { width:8px; height:8px; border-radius:50%; display:inline-block; }
        .na-graph-area {
          height:540px; min-height:420px; width:100%; overflow:hidden;
          position:relative; background:#0b1220;
        }
        .na-graph-area canvas { display:block; cursor:crosshair; }
        .na-graph-footer {
          display:flex; align-items:center; justify-content:space-between;
          flex-wrap:wrap; gap:10px; padding:10px 14px;
          border-top:1px solid #263449; color:#94a3b8; font-size:11px;
        }
        .na-zoom { display:flex; align-items:center; gap:7px; }
        .na-btn {
          background:#1e293b; border:1px solid #3a4b62; color:#e2e8f0;
          border-radius:7px; padding:6px 10px; cursor:pointer; font-size:12px;
        }
        .na-btn:hover { background:#334155; }
        .na-detail { padding:15px; display:flex; flex-direction:column; gap:13px; }
        .na-device-title { display:flex; align-items:center; gap:10px; }
        .na-device-title h3 { margin:0; font-size:15px; color:#f8fafc; overflow-wrap:anywhere; }
        .na-device-title p { margin:4px 0 0; color:#94a3b8; font-size:11px; }
        .na-risk-pill {
          border-radius:20px; padding:5px 9px; font-size:10px; font-weight:700;
          border:1px solid currentColor; white-space:nowrap;
        }
        .na-detail-grid { display:grid; grid-template-columns:1fr 1fr; gap:8px; }
        .na-metric {
          background:#172235; border:1px solid #28384e; border-radius:8px;
          padding:10px; min-width:0;
        }
        .na-metric span { display:block; color:#94a3b8; font-size:10px; }
        .na-metric strong { display:block; margin-top:5px; font-size:14px; overflow-wrap:anywhere; }
        .na-section-label {
          color:#94a3b8; font-size:10px; text-transform:uppercase;
          letter-spacing:.08em; font-weight:700; margin:2px 0 0;
        }
        .na-info-row {
          display:flex; justify-content:space-between; gap:10px;
          padding:7px 0; border-bottom:1px solid #263449; font-size:11px;
        }
        .na-info-row span { color:#94a3b8; }
        .na-info-row strong { color:#e2e8f0; text-align:right; overflow-wrap:anywhere; }
        .na-explanation {
          color:#cbd5e1; background:#172235; border-radius:8px;
          padding:10px; font-size:11px; line-height:1.55;
        }
        .na-peer-list { display:flex; flex-direction:column; gap:6px; max-height:180px; overflow:auto; }
        .na-peer {
          width:100%; text-align:left; display:flex; justify-content:space-between;
          align-items:center; gap:8px; border:1px solid #29394f;
          background:#172235; color:#e2e8f0; padding:8px 9px;
          border-radius:7px; cursor:pointer; font-size:11px;
        }
        .na-peer:hover { border-color:#38bdf8; }
        .na-peer small { color:#94a3b8; }
        .na-ranking { overflow:hidden; }
        .na-ranking-controls {
          display:flex; flex-wrap:wrap; align-items:center; gap:8px;
          padding:12px 14px; border-bottom:1px solid #263449;
        }
        .na-filter {
          padding:7px 12px; border-radius:7px; border:1px solid #334155;
          background:#172235; color:#cbd5e1; cursor:pointer; font-size:11px;
        }
        .na-filter.active { background:#1d4ed8; color:white; border-color:#3b82f6; }
        .na-search {
          margin-left:auto; background:#0b1220; border:1px solid #334155;
          border-radius:7px; color:#e2e8f0; padding:8px 10px;
          min-width:190px; font-size:11px; outline:none;
        }
        .na-table-wrap { max-height:340px; overflow:auto; }
        .na-table { width:100%; border-collapse:collapse; font-size:11px; }
        .na-table th {
          text-align:left; position:sticky; top:0; z-index:1;
          background:#172235; color:#94a3b8; font-weight:600;
          padding:10px 12px;
        }
        .na-table td {
          padding:10px 12px; border-top:1px solid #263449;
          color:#cbd5e1; white-space:nowrap;
        }
        .na-table tr { cursor:pointer; }
        .na-table tbody tr:hover { background:#172235; }
        .na-table tbody tr.selected { background:rgba(37,99,235,.18); }
        .na-level { font-weight:700; }
        .na-empty { padding:22px; text-align:center; color:#94a3b8; font-size:12px; }
        .na-error {
          color:#fbbf24; background:rgba(120,53,15,.2);
          border:1px solid rgba(245,158,11,.3);
          padding:10px 12px; border-radius:8px; font-size:11px;
        }
        .na-loading { color:#94a3b8; padding:20px; font-size:12px; }
        @media(max-width:1000px) {
          .na-layout { grid-template-columns:1fr; }
          .na-detail { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); }
          .na-detail > * { min-width:0; }
        }
        @media(max-width:650px) {
          .na-stats { grid-template-columns:repeat(2,minmax(0,1fr)); }
          .na-graph-area { height:430px; }
          .na-detail { display:flex; }
          .na-search { margin-left:0; width:100%; }
        }
      `}</style>

      <div className="na-heading">
        <div>
          <h2>Network Investigation</h2>
          <p className="na-subtitle">
            Interactive device topology, risk-based node inspection and connected-device analysis
          </p>
        </div>
        <div className="na-legend">
          {(["Low", "Moderate", "High", "Unknown"] as RiskLevel[]).map((level) => (
            <span className="na-legend-item" key={level}>
              <i className="na-dot" style={{ background: COLORS[level] }} />
              {level} risk
            </span>
          ))}
        </div>
      </div>

      <div className="na-stats">
        <div className="na-stat">
          <span>Total graph nodes</span>
          <strong>{counts.total.toLocaleString()}</strong>
        </div>
        <div className="na-stat">
          <span>High-risk devices</span>
          <strong style={{ color: COLORS.High }}>{counts.High.toLocaleString()}</strong>
        </div>
        <div className="na-stat">
          <span>Moderate-risk devices</span>
          <strong style={{ color: COLORS.Moderate }}>{counts.Moderate.toLocaleString()}</strong>
        </div>
        <div className="na-stat">
          <span>Low-risk devices</span>
          <strong style={{ color: COLORS.Low }}>{counts.Low.toLocaleString()}</strong>
        </div>
        <div className="na-stat">
          <span>Network connections</span>
          <strong>{graph.edges.length.toLocaleString()}</strong>
        </div>
      </div>

      {edgeError && (
        <div className="na-error">
          {edgeError} The device nodes can still be displayed, but communication links
          require the network-edges.csv file at public/matrix-data/network-edges.csv.
        </div>
      )}

      <div className="na-layout">
        <div className="na-panel">
          <div className="na-panel-head">
            <h3>Device Network Topology</h3>
            <span style={{ color: "#94a3b8", fontSize: 11 }}>
              Select any node to investigate its neighbourhood
            </span>
          </div>

          <div className="na-graph-area" ref={graphAreaRef}>
            <canvas
              ref={canvasRef}
              onClick={handleCanvasClick}
              aria-label="Interactive network topology graph"
            />
          </div>

          <div className="na-graph-footer">
            <span>
              {loadingEdges
                ? "Loading communication edges..."
                : `${graph.nodes.length.toLocaleString()} nodes · ${graph.edges.length.toLocaleString()} actual connections`}
            </span>
            <div className="na-zoom">
              <button
                className="na-btn"
                onClick={() => setZoom((z) => Math.max(0.55, z - 0.15))}
                type="button"
              >
                −
              </button>
              <span>{Math.round(zoom * 100)}%</span>
              <button
                className="na-btn"
                onClick={() => setZoom((z) => Math.min(2.5, z + 0.15))}
                type="button"
              >
                +
              </button>
              <button className="na-btn" onClick={() => setZoom(1)} type="button">
                Reset
              </button>
            </div>
          </div>
        </div>

        <aside className="na-panel">
          <div className="na-panel-head">
            <h3>Selected Device Details</h3>
          </div>

          {selectedNode ? (
            <div className="na-detail">
              <div className="na-device-title">
                <i
                  className="na-dot"
                  style={{
                    width: 12,
                    height: 12,
                    background: COLORS[selectedNode.level],
                    flexShrink: 0,
                  }}
                />
                <div style={{ minWidth: 0, flex: 1 }}>
                  <h3>{selectedNode.label}</h3>
                  <p>{selectedNode.ip || selectedNode.id}</p>
                </div>
                <span
                  className="na-risk-pill"
                  style={{
                    color: COLORS[selectedNode.level],
                    background: `${COLORS[selectedNode.level]}15`,
                  }}
                >
                  {selectedNode.level}
                </span>
              </div>

              <div className="na-detail-grid">
                {metric(
                  "Risk score",
                  formatScore(selectedNode.riskScore),
                  selectedNode.level === "Unknown"
                    ? undefined
                    : COLORS[selectedNode.level]
                )}
                {metric("Trust score", formatScore(selectedNode.trustScore))}
                {metric("Direct exposure", formatScore(selectedNode.directExposure))}
                {metric("Multi-hop exposure", formatScore(selectedNode.multiHopExposure))}
              </div>

              <div>
                <p className="na-section-label">Device information</p>
                <div className="na-info-row">
                  <span>Device ID</span>
                  <strong>{selectedNode.device?.externalDeviceId || selectedNode.id}</strong>
                </div>
                <div className="na-info-row">
                  <span>IP address</span>
                  <strong>{selectedNode.ip || "N/A"}</strong>
                </div>
                <div className="na-info-row">
                  <span>Device type</span>
                  <strong>{selectedNode.device?.deviceType || "N/A"}</strong>
                </div>
                <div className="na-info-row">
                  <span>Manufacturer</span>
                  <strong>{selectedNode.device?.manufacturer || "N/A"}</strong>
                </div>
                <div className="na-info-row">
                  <span>Network zone</span>
                  <strong>{selectedNode.device?.networkZone || "N/A"}</strong>
                </div>
                <div className="na-info-row">
                  <span>Status</span>
                  <strong>{selectedNode.device?.status || "N/A"}</strong>
                </div>
              </div>

              <div>
                <p className="na-section-label">Network neighbourhood</p>
                <div className="na-detail-grid">
                  {metric("Direct connections", String(directNodes.length))}
                  {metric("Multi-hop devices", String(multiHopNodes.length))}
                </div>
              </div>

              <div>
                <p className="na-section-label">Directly connected devices</p>
                {connectedDevices.length ? (
                  <div className="na-peer-list">
                    {connectedDevices.slice(0, 30).map((peer) => (
                      <button
                        className="na-peer"
                        type="button"
                        key={peer.id}
                        onClick={() => selectNode(peer.id)}
                      >
                        <span style={{ minWidth: 0, overflow: "hidden", textOverflow: "ellipsis" }}>
                          <i
                            className="na-dot"
                            style={{
                              background: COLORS[peer.level],
                              marginRight: 7,
                              verticalAlign: "middle",
                            }}
                          />
                          {peer.label}
                        </span>
                        <small>{peer.level}</small>
                      </button>
                    ))}
                  </div>
                ) : (
                  <div className="na-empty">No direct connection found for this device.</div>
                )}
              </div>

              <div>
                <p className="na-section-label">Assessment explanation</p>
                <div className="na-explanation">
                  {selectedRisk?.explanation ||
                    "No assessment explanation was returned for this device. Risk indicators shown above are taken from the available assessment values."}
                </div>
              </div>

              <div>
                <p className="na-section-label">Assessment information</p>
                <div className="na-info-row">
                  <span>Analysis depth</span>
                  <strong>{selectedRisk?.analysisDepth ?? "N/A"}</strong>
                </div>
                <div className="na-info-row">
                  <span>Assessed at</span>
                  <strong>
                    {selectedRisk?.assessedAt
                      ? new Date(selectedRisk.assessedAt).toLocaleString()
                      : "N/A"}
                  </strong>
                </div>
              </div>
            </div>
          ) : (
            <div className="na-empty">Select a node from the graph or ranking.</div>
          )}
        </aside>
      </div>

      <div className="na-panel na-ranking">
        <div className="na-panel-head">
          <h3>Device Risk Ranking</h3>
          <span style={{ color: "#94a3b8", fontSize: 11 }}>
            Ordered from highest to lowest risk score
          </span>
        </div>

        <div className="na-ranking-controls">
          {(["All", "High", "Moderate", "Low"] as const).map((filter) => (
            <button
              key={filter}
              type="button"
              className={`na-filter ${riskFilter === filter ? "active" : ""}`}
              onClick={() => setRiskFilter(filter)}
            >
              {filter}
              {filter === "All"
                ? ` (${counts.High + counts.Moderate + counts.Low})`
                : ` (${counts[filter]})`}
            </button>
          ))}

          <input
            className="na-search"
            type="search"
            placeholder="Search device or IP address..."
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
        </div>

        <div className="na-table-wrap">
          <table className="na-table">
            <thead>
              <tr>
                <th>Rank</th>
                <th>Device</th>
                <th>IP address</th>
                <th>Risk score</th>
                <th>Trust score</th>
                <th>Direct exposure</th>
                <th>Multi-hop exposure</th>
                <th>Risk category</th>
              </tr>
            </thead>
            <tbody>
              {filteredRanking.map((node, index) => (
                <tr
                  key={node.id}
                  className={selectedId === node.id ? "selected" : ""}
                  onClick={() => selectNode(node.id)}
                >
                  <td>{index + 1}</td>
                  <td>{node.label}</td>
                  <td>{node.ip || "N/A"}</td>
                  <td style={{ color: COLORS[node.level], fontWeight: 700 }}>
                    {formatScore(node.riskScore)}
                  </td>
                  <td>{formatScore(node.trustScore)}</td>
                  <td>{formatScore(node.directExposure)}</td>
                  <td>{formatScore(node.multiHopExposure)}</td>
                  <td>
                    <span
                      className="na-level"
                      style={{ color: COLORS[node.level] }}
                    >
                      {node.level}
                    </span>
                  </td>
                </tr>
              ))}

              {!filteredRanking.length && (
                <tr>
                  <td colSpan={8} className="na-empty">
                    No assessed devices match this risk filter or search.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </section>
  );
};

export default NetworkAnalysis;
