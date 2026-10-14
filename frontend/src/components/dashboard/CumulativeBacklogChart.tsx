import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  LabelList,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import type { BacklogTrendPoint } from "@/types/dashboard";
import {
  formatAxisDate,
  formatCompact,
  formatDate,
  formatNumber,
  formatPercent,
} from "@/lib/format";
import { ChartPanel } from "./ChartPanel";
import { Skeleton } from "@/components/ui/skeleton";

interface Props {
  data: BacklogTrendPoint[];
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
        <path strokeLinecap="round" strokeLinejoin="round" d="M3 17l4-8 4 4 4-6 4 10M3 21h18" />
      </svg>
      <p className="text-sm">No data available for the selected filters</p>
    </div>
  );
}

export function CumulativeBacklogChart({ data, isLoading, latestReportingDate }: Props) {
  const chartData = data.map((p) => ({
    ...p,
    label: formatAxisDate(p.date),
    displayDate: formatDate(p.date),
  }));

  type ChartRow = (typeof chartData)[number];
  const labelFormatter = (_label: string, payload: Array<{ payload?: ChartRow }>) =>
    payload?.[0]?.payload?.displayDate ?? _label;

  const tooltipFormatter = (value: number, name: string) => {
    const labels: Record<string, string> = {
      cumulativeBacklog: "Cumulative Backlog",
      dailyDifference: "Daily Difference",
      plannedQuantity: "Planned",
      reportedQuantity: "Reported",
    };
    return [formatNumber(value), labels[name] ?? name];
  };

  const tooltipStyle = {
    contentStyle: {
      borderRadius: 8,
      border: "1px solid var(--color-border)",
      background: "var(--color-card)",
      fontSize: 12,
    },
    labelFormatter,
    formatter: tooltipFormatter,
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

  if (isLoading) {
    return (
      <ChartPanel
        title="Cumulative Backlog Trend"
        description="Evolution of the remaining production quantity"
      >
        <div className="space-y-3">
          <Skeleton className="h-4 w-32" />
          <Skeleton className="h-[280px] w-full" />
        </div>
      </ChartPanel>
    );
  }

  // ── EMPTY ─────────────────────────────────────────────────────────────────
  if (chartData.length === 0) {
    return (
      <ChartPanel
        title="Cumulative Backlog Trend"
        description="Evolution of the remaining production quantity"
      >
        <EmptyState />
      </ChartPanel>
    );
  }

  // ── SINGLE-DAY ─────────────────────────────────────────────────────────────
  if (chartData.length === 1) {
    const point = chartData[0]!;
    const completionRate =
      point.plannedQuantity > 0 ? (point.reportedQuantity / point.plannedQuantity) * 100 : 0;
    const remaining = Math.max(0, point.plannedQuantity - point.reportedQuantity);
    const progressPct = Math.min(100, completionRate);

    const factSentence =
      point.plannedQuantity === 0
        ? "No planned quantity for this day."
        : remaining === 0
          ? "The planned quantity has been achieved."
          : `${formatNumber(remaining)} unit${remaining === 1 ? "" : "s"} remain to be produced.`;

    return (
      <ChartPanel
        title="Daily Production Gap"
        description={`Planned vs Reported on ${point.displayDate}`}
      >
        {/* Stat rows */}
        <dl className="mb-4 grid grid-cols-2 gap-x-4 gap-y-2 text-sm sm:grid-cols-4">
          {[
            { label: "Planned", value: formatNumber(point.plannedQuantity) },
            { label: "Reported", value: formatNumber(point.reportedQuantity) },
            { label: "Backlog", value: formatNumber(point.cumulativeBacklog) },
            { label: "Completion", value: formatPercent(completionRate) },
          ].map(({ label, value }) => (
            <div key={label}>
              <dt className="text-xs text-muted-foreground">{label}</dt>
              <dd className="font-semibold tabular text-foreground">{value}</dd>
            </div>
          ))}
        </dl>

        {/* Progress bar */}
        {point.plannedQuantity > 0 && (
          <div className="mb-3">
            <div className="flex justify-between text-[11px] text-muted-foreground mb-1">
              <span>Reported / Planned</span>
              <span>{formatPercent(progressPct)}</span>
            </div>
            <div className="h-2.5 w-full overflow-hidden rounded-full bg-muted">
              <div
                className="h-full rounded-full bg-[#EA580C] transition-all"
                style={{ width: `${progressPct}%` }}
                role="progressbar"
                aria-valuenow={progressPct}
                aria-valuemin={0}
                aria-valuemax={100}
              />
            </div>
          </div>
        )}

        {/* Fact sentence */}
        <p className="text-xs text-muted-foreground">{factSentence}</p>

        {/* Single bar for cumulativeBacklog */}
        <div className="mt-4 h-[140px]">
          <ResponsiveContainer width="100%" height="100%">
            <BarChart
              data={chartData}
              margin={{ top: 20, right: 8, left: 0, bottom: 0 }}
              barCategoryGap="50%"
            >
              <CartesianGrid vertical={false} stroke="var(--color-border)" />
              <XAxis {...xAxis} />
              <YAxis {...yAxis} />
              <Tooltip {...tooltipStyle} />
              <Bar
                dataKey="cumulativeBacklog"
                name="cumulativeBacklog"
                radius={[4, 4, 0, 0]}
                maxBarSize={80}
              >
                <Cell fill="var(--color-critical)" fillOpacity={0.85} />
                <LabelList
                  dataKey="cumulativeBacklog"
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

  // ── MULTI-DAY ─────────────────────────────────────────────────────────────
  const reportingNote = latestReportingDate
    ? `Reporting data in this dataset ends ${formatDate(latestReportingDate)}. The cumulative backlog may be understated for orders planned near or after that date.`
    : "Reporting data may be incomplete for orders planned near the end of the dataset period.";

  return (
    <ChartPanel
      title="Cumulative Backlog Trend"
      description="Evolution of the remaining production quantity"
    >
      <div className="h-[280px]">
        <ResponsiveContainer width="100%" height="100%">
          <AreaChart data={chartData} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
            <defs>
              <linearGradient id="gradCumulativeBacklog" x1="0" y1="0" x2="0" y2="1">
                <stop offset="5%" stopColor="var(--color-critical)" stopOpacity={0.22} />
                <stop offset="95%" stopColor="var(--color-critical)" stopOpacity={0.02} />
              </linearGradient>
            </defs>
            <CartesianGrid vertical={false} stroke="var(--color-border)" />
            <XAxis {...xAxis} interval="preserveStartEnd" minTickGap={40} />
            <YAxis {...yAxis} />
            <Tooltip {...tooltipStyle} />
            <Area
              type="monotone"
              dataKey="cumulativeBacklog"
              name="cumulativeBacklog"
              stroke="var(--color-critical)"
              strokeWidth={2.5}
              fill="url(#gradCumulativeBacklog)"
              dot={false}
              activeDot={{ r: 4 }}
            />
          </AreaChart>
        </ResponsiveContainer>
      </div>
      <p className="mt-2 text-[11px] text-muted-foreground/70">{reportingNote}</p>
    </ChartPanel>
  );
}
