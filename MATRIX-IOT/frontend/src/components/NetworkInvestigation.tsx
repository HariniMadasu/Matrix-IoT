
import React, { useMemo, useState } from "react";
import CytoscapeComponent from "react-cytoscapejs";

type Risk = "HIGH" | "MODERATE" | "LOW" | "UNKNOWN";

type Node = {
  id: string;
  label?: string;
  risk?: Risk;
  observedClass?: string;
  assessedRisk?: Risk;
  scanningShare?: number;
  flows?: number;
  trustScore?: number;
  exposureScore?: number;
  ipAddress?: string;
  deviceType?: string;
};

type Edge = {
  source: string;
  target: string;
  flowCount?: number;
};

type Props = {
  nodes: Node[];
  edges: Edge[];
  loading?: boolean;
};

const palette: Record<Risk, string> = {
  HIGH: "#ef4444",
  MODERATE: "#f59e0b",
  LOW: "#22c55e",
  UNKNOWN: "#94a3b8",
};

const categories: Array<Risk | "ALL"> = [
  "ALL",
  "HIGH",
  "MODERATE",
  "LOW",
  "UNKNOWN",
];

export default function NetworkInvestigation({
  nodes,
  edges,
  loading = false,
}: Props) {
  const [filter, setFilter] = useState<Risk | "ALL">("ALL");
  const [selected, setSelected] = useState<string | null>(null);
  const [minimumFlows, setMinimumFlows] = useState(1);

  const maximumFlows = useMemo(() => {
    return Math.max(
      1,
      ...edges.map((edge) => Math.max(1, edge.flowCount ?? 1))
    );
  }, [edges]);

  const selectedNode = useMemo(
    () => nodes.find((node) => node.id === selected),
    [nodes, selected]
  );

  // Keep the selected endpoint and all its actual immediate neighbours.
  const selectedNeighbourIds = useMemo(() => {
    const ids = new Set<string>();

    if (!selected) return ids;

    ids.add(selected);

    edges.forEach((edge) => {
      if (edge.source === selected) ids.add(edge.target);
      if (edge.target === selected) ids.add(edge.source);
    });

    return ids;
  }, [selected, edges]);

  const visibleEdges = useMemo(() => {
    return edges.filter((edge) => {
      const flowCount = Math.max(1, edge.flowCount ?? 1);
      if (flowCount < minimumFlows) return false;

      if (!selected) {
        if (filter === "ALL") return true;

        const sourceNode = nodes.find((node) => node.id === edge.source);
        const targetNode = nodes.find((node) => node.id === edge.target);

        return (
          sourceNode?.risk === filter ||
          targetNode?.risk === filter
        );
      }

      // In investigation mode, show only connections involving the
      // selected device or its immediate neighbours.
      return (
        selectedNeighbourIds.has(edge.source) &&
        selectedNeighbourIds.has(edge.target)
      );
    });
  }, [
    edges,
    nodes,
    filter,
    selected,
    selectedNeighbourIds,
    minimumFlows,
  ]);

  const visibleNodes = useMemo(() => {
    const ids = new Set<string>();

    visibleEdges.forEach((edge) => {
      ids.add(edge.source);
      ids.add(edge.target);
    });

    if (selected) {
      selectedNeighbourIds.forEach((id) => ids.add(id));
    }

    return nodes.filter((node) => {
      if (selected) return ids.has(node.id);

      if (filter === "ALL") {
        return ids.has(node.id) || edges.every(
          (edge) => edge.source !== node.id && edge.target !== node.id
        );
      }

      return (
        ids.has(node.id) &&
        (node.risk || "UNKNOWN") === filter
      );
    });
  }, [nodes, edges, visibleEdges, selected, selectedNeighbourIds, filter]);

  const graphElements = useMemo(() => {
    const nodeElements = visibleNodes.map((node) => {
      const risk = node.risk || "UNKNOWN";

      return {
        data: {
          id: node.id,
          label: node.label || node.id,
          color: palette[risk],
        },
      };
    });

    const visibleIds = new Set(visibleNodes.map((node) => node.id));

    const edgeElements = visibleEdges
      .filter(
        (edge) =>
          visibleIds.has(edge.source) &&
          visibleIds.has(edge.target)
      )
      .map((edge, index) => ({
        data: {
          id: `connection-${index}-${edge.source}-${edge.target}`,
          source: edge.source,
          target: edge.target,
          weight: Math.max(1, edge.flowCount ?? 1),
          label: String(edge.flowCount ?? 1),
        },
      }));

    return [...nodeElements, ...edgeElements];
  }, [visibleNodes, visibleEdges]);

  const peers = useMemo(() => {
    if (!selected) return [];

    const peerMap = new Map<string, number>();

    edges.forEach((edge) => {
      if (edge.source === selected) {
        peerMap.set(
          edge.target,
          (peerMap.get(edge.target) || 0) + (edge.flowCount ?? 1)
        );
      } else if (edge.target === selected) {
        peerMap.set(
          edge.source,
          (peerMap.get(edge.source) || 0) + (edge.flowCount ?? 1)
        );
      }
    });

    return Array.from(peerMap.entries())
      .map(([ip, flows]) => ({ ip, flows }))
      .sort((a, b) => b.flows - a.flows);
  }, [selected, edges]);

  const stylesheet: any[] = [
    {
      selector: "node",
      style: {
        width: 30,
        height: 30,
        label: "data(label)",
        "font-size": 9,
        "font-weight": 600,
        "text-wrap": "wrap",
        "text-max-width": 100,
        "text-valign": "bottom",
        "text-margin-y": 8,
        "background-color": "data(color)",
        color: "#e2e8f0",
        "text-outline-color": "#0f172a",
        "text-outline-width": 2,
        "border-width": 2,
        "border-color": "#0f172a",
      },
    },
    {
      selector: "edge",
      style: {
        width: 2,
        "line-color": "#64748b",
        "target-arrow-color": "#64748b",
        "target-arrow-shape": "triangle",
        "curve-style": "bezier",
        opacity: 0.75,
        label: "data(label)",
        "font-size": 7,
        color: "#cbd5e1",
        "text-background-color": "#0f172a",
        "text-background-opacity": 0.8,
        "text-background-padding": 2,
      },
    },
    {
      selector: "node:selected",
      style: {
        width: 40,
        height: 40,
        "border-width": 5,
        "border-color": "#38bdf8",
        "overlay-opacity": 0.12,
        "overlay-color": "#38bdf8",
      },
    },
  ];

  const handleGraphReady = (cy: any) => {
    cy.off("tap", "node");
    cy.on("tap", "node", (event: any) => {
      setSelected(event.target.id());
    });
  };

  const resetInvestigation = () => {
    setSelected(null);
    setFilter("ALL");
    setMinimumFlows(1);
  };

  const visibleConnectionCount = visibleEdges.length;

  return (
    <section className="rounded-xl border border-slate-700 bg-slate-950 p-4 text-slate-100">
      <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-lg font-semibold">Network Investigation</h2>
          <p className="mt-1 text-xs text-slate-400">
            Actual source-to-destination communication relationships
          </p>
        </div>

        <button
          type="button"
          onClick={resetInvestigation}
          className="rounded-md border border-slate-700 bg-slate-900 px-3 py-2 text-xs text-slate-300 hover:bg-slate-800"
        >
          Reset investigation
        </button>
      </div>

      <div className="mb-4 flex flex-wrap gap-2">
        {categories.map((category) => {
          const count =
            category === "ALL"
              ? nodes.length
              : nodes.filter(
                  (node) => (node.risk || "UNKNOWN") === category
                ).length;

          return (
            <button
              key={category}
              type="button"
              onClick={() => {
                setFilter(category);
                setSelected(null);
              }}
              className={`rounded-md border px-3 py-1.5 text-xs ${
                filter === category && !selected
                  ? "border-sky-400 bg-sky-950 text-white"
                  : "border-slate-700 bg-slate-900 text-slate-300"
              }`}
            >
              {category} ({count})
            </button>
          );
        })}
      </div>

      <div className="mb-4 rounded-lg border border-slate-800 bg-slate-900 p-3">
        <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
          <label htmlFor="flow-threshold" className="text-sm font-medium">
            Connection flow threshold
          </label>
          <span className="text-sm font-semibold text-sky-300">
            {minimumFlows.toLocaleString()} flows
          </span>
        </div>

        <input
          id="flow-threshold"
          type="range"
          min={1}
          max={maximumFlows}
          step={1}
          value={Math.min(minimumFlows, maximumFlows)}
          onChange={(event) =>
            setMinimumFlows(Number(event.target.value))
          }
          className="w-full cursor-pointer accent-sky-500"
        />

        <div className="mt-1 flex justify-between text-[11px] text-slate-500">
          <span>Show all connections</span>
          <span>{maximumFlows.toLocaleString()} flows</span>
        </div>
      </div>

      <div className="mb-3 grid grid-cols-2 gap-3 md:grid-cols-4">
        {[
          { label: "Visible Nodes", value: visibleNodes.length },
          { label: "Visible Connections", value: visibleConnectionCount },
          { label: "Dataset Nodes", value: nodes.length },
          { label: "Dataset Connections", value: edges.length },
        ].map((item) => (
          <div
            key={item.label}
            className="rounded-lg border border-slate-800 bg-slate-900 p-3"
          >
            <p className="text-[11px] text-slate-400">{item.label}</p>
            <p className="mt-1 text-xl font-bold">
              {item.value.toLocaleString()}
            </p>
          </div>
        ))}
      </div>

      {loading ? (
        <div className="flex h-[480px] items-center justify-center text-slate-400">
          Loading network data...
        </div>
      ) : nodes.length === 0 ? (
        <div className="flex h-[480px] items-center justify-center text-slate-400">
          No network nodes were loaded. Check the network CSV files.
        </div>
      ) : (
        <div className="grid gap-4 xl:grid-cols-[minmax(0,1fr)_300px]">
          <div className="h-[560px] overflow-hidden rounded-lg border border-slate-800 bg-slate-900">
            {visibleNodes.length > 0 ? (
              <CytoscapeComponent
                elements={graphElements}
                stylesheet={stylesheet}
                layout={{
                  name: "cose",
                  animate: false,
                  fit: true,
                  padding: 45,
                  nodeRepulsion: 7000,
                  idealEdgeLength: 100,
                  gravity: 0.25,
                  numIter: 700,
                }}
                style={{ width: "100%", height: "100%" }}
                cy={handleGraphReady}
                minZoom={0.2}
                maxZoom={3}
              />
            ) : (
              <div className="flex h-full items-center justify-center text-sm text-slate-400">
                No nodes match the selected filter and flow threshold.
              </div>
            )}
          </div>

          <aside className="rounded-lg border border-slate-800 bg-slate-900 p-3">
            <h3 className="mb-3 font-semibold">Endpoint Investigation</h3>

            {selectedNode ? (
              <>
                <p className="break-all text-sm font-semibold">
                  {selectedNode.label || selectedNode.id}
                </p>

                <p className="mt-1 break-all text-xs text-slate-400">
                  IP: {selectedNode.ipAddress || selectedNode.id}
                </p>

                <div className="mt-3 space-y-2 border-y border-slate-800 py-3 text-xs">
                  <p>
                    Observed activity:{" "}
                    <b>{selectedNode.observedClass || "UNKNOWN"}</b>
                  </p>
                  <p>
                    Observed category:{" "}
                    <b
                      style={{
                        color: palette[selectedNode.risk || "UNKNOWN"],
                      }}
                    >
                      {selectedNode.risk || "UNKNOWN"}
                    </b>
                  </p>
                  <p>
                    Backend assessed risk:{" "}
                    <b>{selectedNode.assessedRisk || "UNKNOWN"}</b>
                  </p>
                  <p>
                    Device type: {selectedNode.deviceType || "—"}
                  </p>
                  <p>
                    Trust score:{" "}
                    {selectedNode.trustScore?.toFixed(3) ?? "—"}
                  </p>
                  <p>
                    Exposure score:{" "}
                    {selectedNode.exposureScore?.toFixed(3) ?? "—"}
                  </p>
                  <p>
                    Scanning share:{" "}
                    {selectedNode.scanningShare !== undefined
                      ? `${(selectedNode.scanningShare * 100).toFixed(1)}%`
                      : "—"}
                  </p>
                  <p>
                    Observed flows:{" "}
                    {selectedNode.flows?.toLocaleString() ?? "—"}
                  </p>
                </div>

                <h4 className="mt-4 text-sm font-semibold">
                  Connected peers ({peers.length})
                </h4>

                <div className="mt-2 max-h-64 space-y-1 overflow-y-auto">
                  {peers.length > 0 ? (
                    peers.map((peer) => (
                      <button
                        key={peer.ip}
                        type="button"
                        onClick={() => setSelected(peer.ip)}
                        className="flex w-full items-center justify-between gap-2 rounded bg-slate-800 px-2 py-2 text-left text-xs hover:bg-slate-700"
                      >
                        <span className="break-all">{peer.ip}</span>
                        <span className="shrink-0 font-semibold text-sky-300">
                          {peer.flows.toLocaleString()}
                        </span>
                      </button>
                    ))
                  ) : (
                    <p className="text-xs text-slate-500">
                      No connected peers in the loaded edge data.
                    </p>
                  )}
                </div>
              </>
            ) : (
              <p className="text-xs leading-5 text-slate-400">
                Select a node in the graph to inspect its observed activity,
                backend assessment and actual connected peers. Selecting a
                node switches the graph to its immediate neighbourhood.
              </p>
            )}

            <div className="mt-4 space-y-2 border-t border-slate-800 pt-3">
              <p className="text-xs font-semibold">Observed activity legend</p>
              {Object.entries(palette).map(([category, color]) => (
                <div
                  key={category}
                  className="flex items-center gap-2 text-xs text-slate-400"
                >
                  <span
                    className="h-2.5 w-2.5 rounded-full"
                    style={{ backgroundColor: color }}
                  />
                  {category}
                </div>
              ))}
            </div>
          </aside>
        </div>
      )}

      <p className="mt-3 text-[11px] leading-5 text-slate-500">
        Connections are taken from the loaded network edge data. The
        category filter represents observed dataset activity; backend
        exposure assessment is shown separately. The flow slider filters
        connections by their recorded flow count.
      </p>
    </section>
  );
}
