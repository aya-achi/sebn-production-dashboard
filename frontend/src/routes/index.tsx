import { useEffect, useRef, useState } from "react";
import { createFileRoute } from "@tanstack/react-router";
import { AlertTriangle, ClipboardList, Gauge, PackageCheck, Trash2 } from "lucide-react";
import { DashboardShell } from "@/components/dashboard/DashboardShell";
import { DashboardFilters } from "@/components/dashboard/DashboardFilters";
import { FreshnessBar } from "@/components/dashboard/FreshnessBar";
import { PlannedVsReportedChart } from "@/components/dashboard/PlannedVsReportedChart";
import { CumulativeBacklogChart } from "@/components/dashboard/CumulativeBacklogChart";
import { BacklogParetoChart } from "@/components/dashboard/BacklogParetoChart";
import {
  ChartsSkeleton,
  DashboardApiError,
  KpiCardsSkeleton,
} from "@/components/dashboard/DashboardDataState";
import { KpiCard } from "@/components/dashboard/KpiCard";
import { useDashboardData } from "@/hooks/useDashboardData";
import { formatNumber, formatPercent } from "@/lib/format";
import { API_ERROR_MESSAGE } from "@/services/api";
import { defaultFilters, type DashboardFilters as Filters } from "@/types/dashboard";

export const Route = createFileRoute("/")({
  head: () => ({
    meta: [
      { title: "Production Overview | SEBN Production Dashboard" },
      {
        name: "description",
        content:
          "Monitor planned production, reported quantities, scrap and backlog for the SEBN welding production area.",
      },
      { property: "og:title", content: "Production Overview | SEBN Production Dashboard" },
      {
        property: "og:description",
        content: "Production monitoring: planned vs reported quantities and backlog.",
      },
    ],
  }),
  component: DashboardPage,
});

function isGlobalScope(filters: Filters): boolean {
  return (
    !filters.startDate &&
    !filters.endDate &&
    filters.status === "ALL" &&
    !filters.partNumber &&
    !filters.fromTime &&
    !filters.toTime
  );
}

function DashboardPage() {
  const [filters, setFilters] = useState<Filters>(defaultFilters);
  const {
    kpis,
    topBacklog,
    productionTrend,
    backlogTrend,
    freshness,
    backlogPareto,
    isLoading,
    isFetching,
    error,
    refetch,
  } = useDashboardData(filters);

  // situationReportingDate: the date-only part of the latest reporting timestamp
  // (WARMDA field, YYYYMMDD via ISO slice) passed to chart footnotes.
  // latestReportedAt format is "2026-08-04T15:58:24"; slice(0,10) gives "2026-08-04"
  // which formatDate() accepts (matches ^\d{4}-\d{2}-\d{2}$).
  const situationReportingDate = freshness?.latestReportedAt?.slice(0, 10) ?? undefined;

  const [lastRefreshedAt, setLastRefreshedAt] = useState<string | null>(null);
  const wasFetchingRef = useRef(false);
  useEffect(() => {
    if (wasFetchingRef.current && !isFetching && !error) {
      setLastRefreshedAt(new Date().toISOString());
    }
    wasFetchingRef.current = isFetching;
  }, [isFetching, error]);

  const errorMessage = error instanceof Error ? error.message : API_ERROR_MESSAGE;
  const global = isGlobalScope(filters);

  return (
    <DashboardShell
      title="Production Overview"
      subtitle="Monitor planned production, reported quantities and backlog in real time."
    >
      {/* 1. Filters */}
      <DashboardFilters value={filters} onApply={setFilters} />

      {/* Freshness bar with Refresh button */}
      <FreshnessBar
        freshness={freshness}
        lastRefreshedAt={lastRefreshedAt}
        isFetching={isFetching}
        onRefresh={() => void refetch()}
      />

      {error && (
        <DashboardApiError
          message={errorMessage}
          onRetry={() => void refetch()}
          isRetrying={isFetching}
        />
      )}

      {isLoading ? (
        <>
          <KpiCardsSkeleton />
          <div className="panel p-4">
            <div className="h-20 animate-pulse rounded bg-muted" />
          </div>
          <div className="grid gap-4 xl:grid-cols-2">
            <ChartsSkeleton />
            <ChartsSkeleton />
          </div>
          <div className="grid gap-4 xl:grid-cols-2">
            <ChartsSkeleton />
            <ChartsSkeleton />
          </div>
          <ChartsSkeleton />
        </>
      ) : kpis ? (
        <>
          {/* 2. Five KPI cards */}
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-5">
            <KpiCard
              label="Planned Quantity"
              value={formatNumber(kpis.plannedQuantity)}
              hint="Total production planned"
              icon={ClipboardList}
              tone="primary"
            />
            <KpiCard
              label="Reported Quantity"
              value={formatNumber(kpis.reportedQuantity)}
              hint="Production reported"
              icon={PackageCheck}
              tone="success"
            />
            <KpiCard
              label="Scrapped Quantity"
              value={formatNumber(kpis.scrappedQuantity)}
              hint="Rejected quantity"
              icon={Trash2}
              tone="warning"
            />
            <KpiCard
              label="Backlog"
              value={formatNumber(kpis.backlog)}
              hint="Remaining quantity to produce"
              icon={AlertTriangle}
              tone="critical"
              emphasis
            />
            <KpiCard
              label="Completion Rate"
              value={formatPercent(kpis.completionRate)}
              hint="Production completion"
              icon={Gauge}
              tone="primary"
              progress={kpis.completionRate}
            />
          </div>

          {/* 3. Charts: Planned vs Reported | Cumulative Backlog */}
          <div className="grid gap-4 xl:grid-cols-2">
            <PlannedVsReportedChart
              data={productionTrend}
              isLoading={isFetching && productionTrend.length === 0}
              latestReportingDate={situationReportingDate}
            />
            <CumulativeBacklogChart
              data={backlogTrend}
              isLoading={isFetching && backlogTrend.length === 0}
              latestReportingDate={situationReportingDate}
            />
          </div>

          {/* 5. Backlog Pareto / Selected Part Performance */}
          <BacklogParetoChart
            data={backlogPareto}
            topBacklog={topBacklog}
            filters={filters}
            isLoading={isFetching && backlogPareto.length === 0 && !filters.partNumber}
          />
        </>
      ) : null}
    </DashboardShell>
  );
}
