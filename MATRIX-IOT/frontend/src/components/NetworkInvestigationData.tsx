
import React, { useEffect, useState } from "react";
import NetworkInvestigation from "./NetworkInvestigation";

type BackendDevice = {
  id: number;
  externalDeviceId: string;
  deviceName?: string;
  ipAddress?: string;
  deviceType?: string;
};

type RiskRecord = {
  deviceId: number;
  externalDeviceId: string;
  trustScore?: number;
  exposureScore?: number;
};

type Risk = "HIGH" | "MODERATE" | "LOW" | "UNKNOWN";

type DeviceNode = {
  id: string;
  label: string;
  risk: Risk;
  observedClass: string;
  assessedRisk: Risk;
  scanningShare?: number;
  flows?: number;
  trustScore?: number;
  exposureScore?: number;
  ipAddress?: string;
  deviceType?: string;
};

type NetworkEdge = {
  source: string;
  target: string;
  flowCount: number;
};

type Props = {
  devices: BackendDevice[];
  risks: RiskRecord[];
};

function parseCSV(text: string): string[][] {
  return text.trim().split(/\r?\n/).slice(1).filter(Boolean).map((line) => {
    const values: string[] = [];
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
        values.push(current.trim());
        current = "";
      } else {
        current += char;
      }
    }

    values.push(current.trim());
    return values;
  });
}

function getObservedRisk(activity?: string): Risk {
  switch ((activity || "").trim().toUpperCase()) {
    case "SCANNING":
      return "HIGH";
    case "MIXED":
      return "MODERATE";
    case "NORMAL":
      return "LOW";
    default:
      return "UNKNOWN";
  }
}

function getAssessedRisk(score?: number): Risk {
  if (score === undefined || !Number.isFinite(score)) {
    return "UNKNOWN";
  }

  if (score >= 0.7) return "HIGH";
  if (score >= 0.35) return "MODERATE";
  return "LOW";
}

export default function NetworkInvestigationData({
  devices,
  risks,
}: Props) {
  const [nodes, setNodes] = useState<DeviceNode[]>([]);
  const [edges, setEdges] = useState<NetworkEdge[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    let cancelled = false;

    async function loadNetworkData() {
      try {
        setLoading(true);
        setError("");

        const [activityResponse, edgeResponse] = await Promise.all([
          fetch("/matrix-data/source-ip-observed-activity.csv"),
          fetch("/matrix-data/network-edges.csv"),
        ]);

        if (!activityResponse.ok || !edgeResponse.ok) {
          throw new Error("Unable to load network CSV files.");
        }

        const [activityText, edgeText] = await Promise.all([
          activityResponse.text(),
          edgeResponse.text(),
        ]);

        const activityRows = parseCSV(activityText);
        const edgeRows = parseCSV(edgeText);

        const deviceByIp = new Map<string, BackendDevice>();

        devices.forEach((device) => {
          if (device.ipAddress) {
            deviceByIp.set(device.ipAddress.trim(), device);
          }
        });

        const riskById = new Map<number, RiskRecord>();

        risks.forEach((risk) => {
          riskById.set(risk.deviceId, risk);
        });

        const nodeMap = new Map<string, DeviceNode>();

        activityRows.forEach((row) => {
          const [
            ip,
            totalFlows,
            ,
            ,
            ,
            ,
            ,
            scanningShare,
            activityClass,
          ] = row;

          const address = (ip || "").trim();
          if (!address) return;

          const device = deviceByIp.get(address);
          const assessment = device
            ? riskById.get(device.id)
            : undefined;

          nodeMap.set(address, {
            id: address,
            label: device?.deviceName || device?.externalDeviceId || address,

            // Used by graph filters: based on observed CSV activity.
            risk: getObservedRisk(activityClass),

            observedClass: (activityClass || "UNKNOWN").toUpperCase(),

            // Kept separately: based on backend assessment.
            assessedRisk: getAssessedRisk(assessment?.exposureScore),

            scanningShare: Number(scanningShare) || 0,
            flows: Number(totalFlows) || 0,
            trustScore: assessment?.trustScore,
            exposureScore: assessment?.exposureScore,
            ipAddress: address,
            deviceType: device?.deviceType,
          });
        });

        const parsedEdges: NetworkEdge[] = [];

        edgeRows.forEach((row) => {
          const [sourceValue, targetValue, flowValue] = row;

          const source = (sourceValue || "").trim();
          const target = (targetValue || "").trim();

          if (!source || !target) return;

          if (!nodeMap.has(source)) {
            nodeMap.set(source, {
              id: source,
              label: source,
              risk: "UNKNOWN",
              observedClass: "UNKNOWN",
              assessedRisk: "UNKNOWN",
            });
          }

          if (!nodeMap.has(target)) {
            nodeMap.set(target, {
              id: target,
              label: target,
              risk: "UNKNOWN",
              observedClass: "UNKNOWN",
              assessedRisk: "UNKNOWN",
            });
          }

          parsedEdges.push({
            source,
            target,
            flowCount: Number(flowValue) || 1,
          });
        });

        if (!cancelled) {
          setNodes(Array.from(nodeMap.values()));
          setEdges(parsedEdges);
        }
      } catch (err) {
        if (!cancelled) {
          setError(
            err instanceof Error ? err.message : "Network data loading failed."
          );
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    loadNetworkData();

    return () => {
      cancelled = true;
    };
  }, [devices, risks]);

  if (error) {
    return (
      <div className="rounded-lg border border-red-500/30 bg-red-950/30 p-4 text-sm text-red-300">
        {error}
      </div>
    );
  }

  return (
    <NetworkInvestigation
      nodes={nodes}
      edges={edges}
      loading={loading}
    />
  );
}
