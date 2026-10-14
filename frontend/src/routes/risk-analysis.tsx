import { useState, useEffect } from "react";
import { createFileRoute } from "@tanstack/react-router";
import { DashboardShell } from "@/components/dashboard/DashboardShell";
import { DashboardApiError } from "@/components/dashboard/DashboardDataState";
import { RiskAnalysisTable } from "@/components/dashboard/RiskAnalysisTable";
import { getRiskAnalysis } from "@/services/riskService";
import { API_ERROR_MESSAGE } from "@/services/api";
import type { RiskScore } from "@/types/risk";

export const Route = createFileRoute("/risk-analysis")({
  head: () => ({
    meta: [
      { title: "Risk Analysis | SEBN Production Dashboard" },
      {
        name: "description",
        content:
          "Analyze production risks based on backlog, stock levels, and order complexity. Identify critical references requiring immediate attention.",
      },
      { property: "og:title", content: "Risk Analysis | SEBN Production Dashboard" },
      {
        property: "og:description",
        content: "View risk scores, factors, and recommendations for all production references.",
      },
    ],
  }),
  component: RiskAnalysisPage,
});

function RiskAnalysisPage() {
  const [riskScores, setRiskScores] = useState<RiskScore[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<Error | null>(null);

  const fetchRiskAnalysis = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await getRiskAnalysis({});
      setRiskScores(data);
    } catch (err) {
      setError(err instanceof Error ? err : new Error(API_ERROR_MESSAGE));
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchRiskAnalysis();
  }, []);

  const errorMessage = error instanceof Error ? error.message : API_ERROR_MESSAGE;

  return (
    <DashboardShell
      title="Risk Analysis"
      subtitle="Analyze production risks based on backlog, stock levels, and order complexity."
    >
      {error && (
        <DashboardApiError
          message={errorMessage}
          onRetry={() => void fetchRiskAnalysis()}
          isRetrying={isLoading}
        />
      )}
      <RiskAnalysisTable
        riskScores={riskScores}
        isLoading={isLoading}
        onRefresh={() => void fetchRiskAnalysis()}
      />
    </DashboardShell>
  );
}
