import {
  Bar,
  CartesianGrid,
  Cell,
  ComposedChart,
  Legend,
  Line,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type { BacklogParetoRowDTO, DashboardFilters, TopBacklogPart } from "@/types/dashboard";
import { formatCompact, formatNumber, formatPercent } from "@/lib/format";
import { ChartPanel } from "./ChartPanel";
import { Skeleton } from "@/components/ui/skeleton";

// ── Color tokens ──────────────────────────────────────────────────────────────
const COLOR_BAR = "#3B82F6"; // blue-500
const COLOR_LINE = "#EA580C"; // orange-600
const COLOR_THRESHOLD = "#EF4444"; // red-500

interface Props {
  /** Pareto rows from /api/dashboard/backlog-pareto */
  data: BacklogParetoRowDTO[];
  /** Top-backlog data from /api/dashboard/top-backlog (used for single-PN view) */
  topBacklog: TopBacklogPart[];
  /** Active filters — used to detect single-PN mode */
  filters: DashboardFilters;
  isLoading: boolean;
}

// ─────────────────────────────────────────────────────────────────────────────
// SINGLE-PN MODE  (partNumber filter is active)
// ─────────────────────────────────────────────────────────────────────────────

function SelectedPartPerformance({ pn, topBacklog }: { pn: string; topBacklog: TopBacklogPart[] }) {
  // Reuse top-backlog data — avoids an extra API call for the same PN
  const part = topBacklog.find((p) => p.partNumber === pn);

  if (!part && topBacklog.length === 0) {
    return (
      <ChartPanel title="Selected Part Performance" description={`Part Number: ${pn}`}>
        <div className="flex h-[200px] flex-col items-center justify-center gap-2 text-muted-foreground">
          <p className="text-sm">No backlog data found for {pn}</p>
        </div>
      </ChartPanel>
    );
  }

  // Even if the PN is not in top-backlog (backlog = 0), show it clearly
  const backlog = part?.backlog ?? 0;

  return (
    <ChartPanel
      title="Selected Part Performance"
      description={`Backlog detail for part number: ${pn}`}
    >
      <div className="space-y-4">
        {/* Part identifier */}
        <div>
          <div className="text-xs text-muted-foreground uppercase tracking-wider">Part Number</div>
          <div className="font-mono text-base font-semibold text-foreground">{pn}</div>
        </div>

        {/* Backlog value */}
        <div className="grid grid-cols-2 gap-4">
          <div>
            <div className="text-[11px] text-muted-foreground">Remaining Backlog</div>
            <div className="text-xl font-bold tabular text-critical">{formatNumber(backlog)}</div>
          </div>
        </div>

        {/* Progress bar */}
        {backlog === 0 ? (
          <p className="text-sm text-muted-foreground">
            No remaining backlog for this part number.
          </p>
        ) : (
          <p className="text-sm text-muted-foreground">
            {formatNumber(backlog)} unit{backlog === 1 ? "" : "s"} remaining for {pn}.
          </p>
        )}
      </div>
    </ChartPanel>
  );
}

// ─────────────────────────────────────────────────────────────────────────────
// PARETO CHART  (no partNumber filter)
// ─────────────────────────────────────────────────────────────────────────────

function EmptyState() {
  return (
    <div className="flex h-[320px] flex-col items-center justify-center gap-2 text-muted-foreground">
      <svg
        className="h-8 w-8 opacity-30"
        fill="none"
        viewBox="0 0 24 24"
        stroke="currentColor"
        strokeWidth={1.5}
        aria-hidden="true"
      >
        <path strokeLinecap="round" strokeLinejoin="round" d="M3 3v18h18M7 16l4-5 4 3 4-4" />
      </svg>
      <p className="text-sm">No positive backlog found for the selected filters</p>
    </div>
  );
}

// Custom label for the 80% reference line
function ThresholdLabel() {
  return (
    <text x={4} y={-4} fill={COLOR_THRESHOLD} fontSize={10} fontWeight={600}>
      80% threshold
    </text>
  );
}

// ─────────────────────────────────────────────────────────────────────────────
// MAIN EXPORT
// ─────────────────────────────────────────────────────────────────────────────

export function BacklogParetoChart({ data, topBacklog, filters, isLoading }: Props) {
  const hasPartNumberFilter = filters.partNumber.trim().length > 0;

  // ── Single-PN mode ─────────────────────────────────────────────────────────
  if (hasPartNumberFilter) {
    return <SelectedPartPerformance pn={filters.partNumber.trim()} topBacklog={topBacklog} />;
  }

  // ── Loading ────────────────────────────────────────────────────────────────
  if (isLoading) {
    return (
      <ChartPanel
        title="Backlog Pareto by Part Number"
        description="Top 30 parts by backlog. Percentages relative to global positive backlog."
      >
        <div className="space-y-3">
          <Skeleton className="h-4 w-40" />
          <Skeleton className="h-[320px] w-full" />
        </div>
      </ChartPanel>
    );
  }

  // ── Empty ──────────────────────────────────────────────────────────────────
  if (data.length === 0) {
    return (
      <ChartPanel
        title="Backlog Pareto by Part Number"
        description="Top 30 parts by backlog. Percentages relative to global positive backlog."
      >
        <EmptyState />
      </ChartPanel>
    );
  }

  // ── Pareto chart ───────────────────────────────────────────────────────────
  const maxBacklog = Math.max(...data.map((d) => d.backlog));

  return (
    <ChartPanel
      title="Backlog Pareto by Part Number"
      description="Top 30 parts by backlog. Percentages relative to global positive backlog."
    >
      <div className="h-[320px]">
        <ResponsiveContainer width="100%" height="100%">
          <ComposedChart data={data} margin={{ top: 20, right: 48, left: 0, bottom: 48 }}>
            <CartesianGrid vertical={false} stroke="var(--color-border)" />

            <XAxis
              dataKey="partNumber"
              tick={{ fontSize: 10, fill: "var(--color-muted-foreground)" }}
              axisLine={{ stroke: "var(--color-border)" }}
              tickLine={false}
              angle={-35}
              textAnchor="end"
              interval={0}
              height={64}
            />

            {/* Left Y-axis: backlog quantity */}
            <YAxis
              yAxisId="qty"
              orientation="left"
              tickFormatter={(v: number) => formatCompact(v)}
              tick={{ fontSize: 11, fill: "var(--color-muted-foreground)" }}
              axisLine={false}
              tickLine={false}
              width={52}
            />

            {/* Right Y-axis: cumulative % */}
            <YAxis
              yAxisId="pct"
              orientation="right"
              domain={[0, 100]}
              tickFormatter={(v: number) => `${v}%`}
              tick={{ fontSize: 11, fill: "var(--color-muted-foreground)" }}
              axisLine={false}
              tickLine={false}
              width={40}
            />

            <Tooltip
              contentStyle={{
                borderRadius: 8,
                border: "1px solid var(--color-border)",
                background: "var(--color-card)",
                fontSize: 12,
              }}
              formatter={(value: number, name: string) => {
                if (name === "backlog") return [formatNumber(value), "Backlog"];
                if (name === "cumulativePercentage")
                  return [`${value.toFixed(2)}%`, "Cumulative % of global backlog"];
                return [value, name];
              }}
              labelFormatter={(label) => `Part: ${label}`}
            />

            <Legend
              iconSize={8}
              formatter={(name: string) => (
                <span style={{ fontSize: 11, color: "var(--color-muted-foreground)" }}>
                  {name === "backlog" ? "Backlog Qty" : "Cumulative % of global"}
                </span>
              )}
            />

            {/* 80% reference line on the percentage axis */}
            <ReferenceLine
              yAxisId="pct"
              y={80}
              stroke={COLOR_THRESHOLD}
              strokeDasharray="5 4"
              strokeWidth={1.5}
              label={<ThresholdLabel />}
            />

            {/* Bars — backlog quantity */}
            <Bar yAxisId="qty" dataKey="backlog" name="backlog" radius={[3, 3, 0, 0]}>
              {data.map((entry) => (
                <Cell
                  key={entry.partNumber}
                  fill={COLOR_BAR}
                  fillOpacity={entry.backlog === maxBacklog ? 0.9 : 0.65}
                />
              ))}
            </Bar>

            {/* Line — cumulative percentage */}
            <Line
              yAxisId="pct"
              type="monotone"
              dataKey="cumulativePercentage"
              name="cumulativePercentage"
              stroke={COLOR_LINE}
              strokeWidth={2}
              dot={{ r: 3, fill: COLOR_LINE, stroke: "#fff", strokeWidth: 1 }}
              activeDot={{ r: 5 }}
            />
          </ComposedChart>
        </ResponsiveContainer>
      </div>

      {/* Individual percentage tooltip-style legend */}
      <p className="mt-1 text-[11px] text-muted-foreground">
        {data.length} part{data.length !== 1 ? "s" : ""} shown (top 30 by backlog).
        Percentages are relative to the global positive backlog.
        Cumulative %: {data.at(-1)?.cumulativePercentage?.toFixed(2) ?? "—"}%
      </p>
    </ChartPanel>
  );
}
