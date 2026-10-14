import {
  Bar,
  BarChart,
  CartesianGrid,
  ComposedChart,
  LabelList,
  Legend,
  Line,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type { ProductionTrendPoint } from "@/types/dashboard";
import {
  formatAxisDate,
  formatCompact,
  formatDate,
  formatNumber,
  formatPercent,
} from "@/lib/format";
import { ChartPanel } from "./ChartPanel";
import { Skeleton } from "@/components/ui/skeleton";

// ── Color tokens ──────────────────────────────────────────────────────────────
const COLOR_PLANNED = "#94A3B8"; // slate-400
const COLOR_REPORTED = "#EA580C"; // orange-600

interface Props {
  data: ProductionTrendPoint[];
  isLoading: boolean;
  /**
   * Latest valid reporting date in the imported dataset (YYYYMMDD from MAX WARMDA).
   * When provided, a data-completeness note is shown on the multi-day chart.
   */
  latestReportingDate?: string | null | undefined;
}

function EmptyState() {
  return (
    <div className="flex h-[280px] flex-col items-center justify-center gap-2 text-muted-foreground">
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
      <p className="text-sm">No data available for the selected filters</p>
    </div>
  );
}

export function PlannedVsReportedChart({ data, isLoading, latestReportingDate }: Props) {
  const chartData = data.map((p) => ({
    ...p,
    label: formatAxisDate(p.date),
    displayDate: formatDate(p.date),
  }));

  // Shared tooltip label — always reads from payload.date, never from the axis label alone
  type ChartRow = (typeof chartData)[number];
  const labelFormatter = (_label: string, payload: Array<{ payload?: ChartRow }>) =>
    payload?.[0]?.payload?.displayDate ?? _label;

  const tooltipStyle = {
    contentStyle: {
      borderRadius: 8,
      border: "1px solid var(--color-border)",
      background: "var(--color-card)",
      fontSize: 12,
    },
    labelFormatter,
    formatter: (value: number, name: string) => [
      formatNumber(value),
      name === "Planned" ? "Planned" : "Reported",
    ],
  } as const;

  const xAxis = {
    dataKey: "label" as const,
    tick: { fontSize: 11, fill: "var(--color-muted-foreground)" } as const,
    axisLine: { stroke: "var(--color-border)" } as const,
    tickLine: false,
  };
  const yAxis = {
    tickFormatter: (v: number) => formatCompact(v),
    tick: { fontSize: 11, fill: "var(--color-muted-foreground)" } as const,
    axisLine: false,
    tickLine: false,
    width: 52,
  };
  const legend = {
    iconType: "circle" as const,
    iconSize: 8,
    formatter: (name: string) => (
      <span style={{ fontSize: 11, color: "var(--color-muted-foreground)" }}>{name}</span>
    ),
  };

  if (isLoading) {
    return (
      <ChartPanel
        title="Planned vs Reported Over Time"
        description="Daily planned and reported quantities"
      >
        <div className="space-y-3">
          <Skeleton className="h-4 w-32" />
          <Skeleton className="h-[280px] w-full" />
        </div>
      </ChartPanel>
    );
  }

  // ── SINGLE-DAY MODE ───────────────────────────────────────────────────────
  if (chartData.length === 1) {
    const point = chartData[0]!;
    const completionRate =
      point.plannedQuantity > 0 ? (point.reportedQuantity / point.plannedQuantity) * 100 : 0;

    return (
      <ChartPanel
        title="Daily Production Performance"
        description={`Performance on ${point.displayDate}`}
      >
        {/* Completion rate summary line */}
        <p className="mb-3 text-xs text-muted-foreground">
          Completion rate:{" "}
          <span className="font-semibold text-foreground">{formatPercent(completionRate)}</span>
          {" — "}
          {point.reportedQuantity >= point.plannedQuantity && point.plannedQuantity > 0
            ? "Planned quantity achieved."
            : point.plannedQuantity === 0
              ? "No planned quantity for this day."
              : `${formatNumber(Math.max(0, point.plannedQuantity - point.reportedQuantity))} units remain.`}
        </p>

        <div className="h-[240px]">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart
              data={chartData}
              margin={{ top: 24, right: 8, left: 0, bottom: 0 }}
              barCategoryGap="30%"
              barGap={6}
            >
              <CartesianGrid vertical={false} stroke="var(--color-border)" />
              <XAxis {...xAxis} />
              <YAxis {...yAxis} />
              <Tooltip {...tooltipStyle} />
              <Legend {...legend} />

              <Bar
                dataKey="plannedQuantity"
                name="Planned"
                fill={COLOR_PLANNED}
                fillOpacity={0.75}
                radius={[3, 3, 0, 0]}
              >
                <LabelList
                  dataKey="plannedQuantity"
                  position="top"
                  formatter={(v: number) => formatCompact(v)}
                  style={{ fill: "var(--color-foreground)", fontSize: 11, fontWeight: 600 }}
                />
              </Bar>
              <Bar
                dataKey="reportedQuantity"
                name="Reported"
                fill={COLOR_REPORTED}
                fillOpacity={0.85}
                radius={[3, 3, 0, 0]}
              >
                <LabelList
                  dataKey="reportedQuantity"
                  position="top"
                  formatter={(v: number) => formatCompact(v)}
                  style={{ fill: "var(--color-foreground)", fontSize: 11, fontWeight: 600 }}
                />
              </Bar>
            </BarChart>
          </ResponsiveContainer>
        </div>
      </ChartPanel>
    );
  }

  // ── EMPTY STATE ───────────────────────────────────────────────────────────
  if (chartData.length === 0) {
    return (
      <ChartPanel
        title="Planned vs Reported Over Time"
        description="Daily planned and reported quantities"
      >
        <EmptyState />
      </ChartPanel>
    );
  }

  // ── MULTI-DAY MODE ────────────────────────────────────────────────────────
  const reportingNote = latestReportingDate
    ? `Reporting data in this dataset ends ${formatDate(latestReportingDate)}. Orders planned near or after that date may show incomplete quantities.`
    : "Reporting data may be incomplete for orders planned near the end of the dataset period.";

  return (
    <ChartPanel
      title="Planned vs Reported Over Time"
      description="Daily planned and reported quantities for the selected period"
    >
      <div className="h-[280px]">
        <ResponsiveContainer width="100%" height="100%">
          <ComposedChart data={chartData} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
            <CartesianGrid vertical={false} stroke="var(--color-border)" />
            <XAxis {...xAxis} interval="preserveStartEnd" minTickGap={40} />
            <YAxis {...yAxis} />
            <Tooltip {...tooltipStyle} />
            <Legend {...legend} />

            <Bar
              dataKey="plannedQuantity"
              name="Planned"
              fill={COLOR_PLANNED}
              fillOpacity={0.65}
              barSize={12}
              radius={[3, 3, 0, 0]}
            />
            <Line
              type="monotone"
              dataKey="reportedQuantity"
              name="Reported"
              stroke={COLOR_REPORTED}
              strokeWidth={2.5}
              dot={false}
              activeDot={{ r: 5, fill: COLOR_REPORTED, stroke: "#fff", strokeWidth: 2 }}
            />
          </ComposedChart>
        </ResponsiveContainer>
      </div>
      <p className="mt-2 text-[11px] text-muted-foreground/70">{reportingNote}</p>
    </ChartPanel>
  );
}
