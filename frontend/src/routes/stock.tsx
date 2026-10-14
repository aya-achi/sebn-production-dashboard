import { useState, useEffect } from "react";
import { createFileRoute } from "@tanstack/react-router";
import { DashboardShell } from "@/components/dashboard/DashboardShell";
import { DashboardApiError } from "@/components/dashboard/DashboardDataState";
import { StockSnapshotsTable } from "@/components/dashboard/StockSnapshotsTable";
import { getStockSnapshots } from "@/services/stockService";
import { API_ERROR_MESSAGE } from "@/services/api";
import type { StockSnapshot } from "@/types/stock";

export const Route = createFileRoute("/stock")({
  head: () => ({
    meta: [
      { title: "Stock Snapshots | SEBN Production Dashboard" },
      {
        name: "description",
        content:
          "View current stock levels by part number with current and nominal stock levels. Stocks below nominal are highlighted.",
      },
      { property: "og:title", content: "Stock Snapshots | SEBN Production Dashboard" },
      {
        property: "og:description",
        content: "Filter stock snapshots by part number and status (below nominal or OK).",
      },
    ],
  }),
  component: StockPage,
});

function StockPage() {
  const [snapshots, setSnapshots] = useState<StockSnapshot[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<Error | null>(null);

  const fetchSnapshots = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await getStockSnapshots();
      setSnapshots(data);
    } catch (err) {
      setError(err instanceof Error ? err : new Error(API_ERROR_MESSAGE));
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchSnapshots();
  }, []);

  const errorMessage = error instanceof Error ? error.message : API_ERROR_MESSAGE;

  return (
    <DashboardShell
      title="Stock Snapshots"
      subtitle="View current stock levels by part number. Stocks below nominal are highlighted."
    >
      {error && (
        <DashboardApiError
          message={errorMessage}
          onRetry={() => void fetchSnapshots()}
          isRetrying={isLoading}
        />
      )}
      <StockSnapshotsTable
        snapshots={snapshots}
        isLoading={isLoading}
        onRefresh={() => void fetchSnapshots()}
      />
    </DashboardShell>
  );
}
