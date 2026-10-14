import { useState, useEffect } from "react";
import { createFileRoute } from "@tanstack/react-router";
import { DashboardShell } from "@/components/dashboard/DashboardShell";
import { DashboardApiError } from "@/components/dashboard/DashboardDataState";
import { ProductionNeedsTable } from "@/components/dashboard/ProductionNeedsTable";
import { getProductionNeeds } from "@/services/productionService";
import { API_ERROR_MESSAGE } from "@/services/api";
import type { ProductionNeed } from "@/types/production";

export const Route = createFileRoute("/production-needs")({
  head: () => ({
    meta: [
      { title: "Production Needs | SEBN Production Dashboard" },
      {
        name: "description",
        content:
          "View immediate production needs based on backlog and stock levels. Parts with no stock data are highlighted.",
      },
      { property: "og:title", content: "Production Needs | SEBN Production Dashboard" },
      {
        property: "og:description",
        content:
          "Calculate immediate and adjusted production needs from open orders and stock snapshots.",
      },
    ],
  }),
  component: ProductionNeedsPage,
});

function ProductionNeedsPage() {
  const [needs, setNeeds] = useState<ProductionNeed[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<Error | null>(null);

  const fetchNeeds = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await getProductionNeeds();
      setNeeds(data);
    } catch (err) {
      setError(err instanceof Error ? err : new Error(API_ERROR_MESSAGE));
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchNeeds();
  }, []);

  const errorMessage = error instanceof Error ? error.message : API_ERROR_MESSAGE;

  return (
    <DashboardShell
      title="Production Needs"
      subtitle="Immediate production needs based on backlog and stock levels. Parts without stock data are highlighted."
    >
      {error && (
        <DashboardApiError
          message={errorMessage}
          onRetry={() => void fetchNeeds()}
          isRetrying={isLoading}
        />
      )}
      <ProductionNeedsTable
        needs={needs}
        isLoading={isLoading}
        onRefresh={() => void fetchNeeds()}
      />
    </DashboardShell>
  );
}
