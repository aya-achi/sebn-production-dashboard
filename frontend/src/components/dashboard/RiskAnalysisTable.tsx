import { useState, useMemo } from "react";
import { Input } from "@/components/ui/input";
import { Button } from "@/components/ui/button";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Search, X, AlertCircle } from "lucide-react";
import {
  Pagination,
  PaginationContent,
  PaginationItem,
  PaginationLink,
  PaginationNext,
  PaginationPrevious,
} from "@/components/ui/pagination";
import type { RiskScore } from "@/types/risk";
import { formatNumber } from "@/lib/format";
import { cn } from "@/lib/utils";

interface RiskAnalysisTableProps {
  riskScores: RiskScore[];
  isLoading?: boolean;
  onRefresh?: () => void;
}

// Helper functions for user-friendly labels
const getFactorLabel = (factorName: string): string => {
  const labelMap: Record<string, string> = {
    BACKLOG_COVERAGE: "Insufficient Stock for Backlog",
    NOMINAL_GAP: "Stock Below Target Level",
    ORDERS_COMPLEXITY: "Open Order Volume",
  };
  return labelMap[factorName] || factorName;
};

const getRiskLevelLabel = (level: string): string => {
  const labelMap: Record<string, string> = {
    LOW: "Low",
    MEDIUM: "Moderate",
    HIGH: "High",
    CRITICAL: "Critical",
  };
  return labelMap[level] || level;
};

const getFactorDescription = (factorName: string, factorDescription: string): string => {
  // Use human-readable descriptions based on factor type
  if (factorName === "BACKLOG_COVERAGE") {
    return "Current stock does not cover the remaining backlog.";
  }
  if (factorName === "NOMINAL_GAP") {
    return "Current stock is below the nominal target.";
  }
  if (factorName === "ORDERS_COMPLEXITY") {
    return "The number of open orders contributes to the risk assessment.";
  }
  return factorDescription;
};

export function RiskAnalysisTable({ riskScores, isLoading, onRefresh }: RiskAnalysisTableProps) {
  const [partNumberFilter, setPartNumberFilter] = useState("");
  const [riskLevelFilter, setRiskLevelFilter] = useState<
    "all" | "LOW" | "MEDIUM" | "HIGH" | "CRITICAL"
  >("all");
  const [currentPage, setCurrentPage] = useState(1);
  const [rowsPerPage, setRowsPerPage] = useState(25);
  const [expandedRow, setExpandedRow] = useState<string | null>(null);

  const filteredRiskScores = useMemo(() => {
    return riskScores.filter((risk) => {
      const matchesPart =
        !partNumberFilter || risk.partNumber.toLowerCase().includes(partNumberFilter.toLowerCase());

      let matchesRiskLevel = true;
      if (riskLevelFilter !== "all") {
        matchesRiskLevel = risk.riskLevel === riskLevelFilter;
      }

      return matchesPart && matchesRiskLevel;
    });
  }, [riskScores, partNumberFilter, riskLevelFilter]);

  const totalPages = Math.ceil(filteredRiskScores.length / rowsPerPage);
  const startIndex = (currentPage - 1) * rowsPerPage;
  const paginatedRiskScores = filteredRiskScores.slice(startIndex, startIndex + rowsPerPage);

  const getRiskLevelColor = (level: string) => {
    switch (level) {
      case "LOW":
        return "bg-success-soft text-success border-success/20";
      case "MEDIUM":
        return "bg-warning-soft text-warning border-warning/20";
      case "HIGH":
        return "bg-orange-100 text-orange-800 border-orange-300";
      case "CRITICAL":
        return "bg-critical-soft text-critical border-critical/20";
      default:
        return "bg-muted text-muted-foreground border-border";
    }
  };

  const riskLevelCounts = useMemo(() => {
    return {
      total: riskScores.length,
      low: riskScores.filter((r) => r.riskLevel === "LOW").length,
      medium: riskScores.filter((r) => r.riskLevel === "MEDIUM").length,
      high: riskScores.filter((r) => r.riskLevel === "HIGH").length,
      critical: riskScores.filter((r) => r.riskLevel === "CRITICAL").length,
    };
  }, [riskScores]);

  if (isLoading) {
    return (
      <div className="flex items-center justify-center py-12">
        <div className="text-center">
          <div className="animate-spin rounded-full h-8 w-8 border-b-2 border-foreground mx-auto mb-4"></div>
          <p className="text-muted-foreground">Loading risk analysis...</p>
        </div>
      </div>
    );
  }

  if (riskScores.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center py-12">
        <AlertCircle className="h-12 w-12 text-muted-foreground mb-4" />
        <p className="text-muted-foreground mb-4">No risk data available</p>
        <Button onClick={onRefresh} variant="outline">
          Refresh
        </Button>
      </div>
    );
  }

  return (
    <section className="panel overflow-hidden">
      <div className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-4 border-b border-border px-4 py-3.5 sm:flex sm:justify-between">
        <div className="min-w-0">
          <h2 className="truncate text-sm font-semibold tracking-tight text-foreground">
            Risk Analysis
          </h2>
          <p className="mt-0.5 text-xs text-muted-foreground">
            {formatNumber(riskLevelCounts.total)} references •{" "}
            {formatNumber(riskLevelCounts.critical)} critical
          </p>
        </div>
        <span className="tabular shrink-0 rounded border border-border bg-muted px-2 py-1 text-xs text-muted-foreground">
          {formatNumber(filteredRiskScores.length)} filtered
        </span>
      </div>

      <div className="border-b border-border px-4 py-3">
        <div className="flex flex-wrap gap-2">
          <div className="relative flex-1 min-w-[200px]">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              placeholder="Filter by part number..."
              value={partNumberFilter}
              onChange={(e) => setPartNumberFilter(e.target.value)}
              className="pl-8 h-9 text-sm"
            />
            {partNumberFilter && (
              <Button
                variant="ghost"
                size="sm"
                className="absolute right-1 top-1/2 transform -translate-y-1/2 h-6 w-6 p-0"
                onClick={() => setPartNumberFilter("")}
              >
                <X className="h-4 w-4" />
              </Button>
            )}
          </div>
          <Select
            value={riskLevelFilter}
            onValueChange={(value: "all" | "LOW" | "MEDIUM" | "HIGH" | "CRITICAL") =>
              setRiskLevelFilter(value)
            }
          >
            <SelectTrigger className="w-[140px] h-9 text-sm">
              <SelectValue placeholder="Risk Level" />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="all">All Levels</SelectItem>
              <SelectItem value="LOW">Low</SelectItem>
              <SelectItem value="MEDIUM">Moderate</SelectItem>
              <SelectItem value="HIGH">High</SelectItem>
              <SelectItem value="CRITICAL">Critical</SelectItem>
            </SelectContent>
          </Select>
          {onRefresh && (
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => onRefresh()}
              disabled={isLoading}
              className="h-9"
            >
              Refresh
            </Button>
          )}
        </div>
      </div>

      <div className="overflow-x-auto">
        <table className="w-full min-w-[600px] border-collapse text-sm">
          <thead>
            <tr className="bg-surface text-left text-[11px] uppercase tracking-wider text-muted-foreground">
              <th className="px-4 py-2.5 font-semibold">Part Number</th>
              <th className="px-4 py-2.5 font-semibold">Description</th>
              <th className="px-4 py-2.5 text-right font-semibold">Risk Score</th>
              <th className="px-4 py-2.5 font-semibold">Risk Level</th>
              <th className="px-4 py-2.5 font-semibold">Main Reason</th>
              <th className="px-4 py-2.5 font-semibold">Actions</th>
            </tr>
          </thead>
          <tbody>
            {paginatedRiskScores.map((risk) => (
              <>
                <tr
                  key={risk.partNumber}
                  className="border-t border-border transition-colors hover:bg-surface"
                >
                  <td className="px-4 py-3 font-medium text-foreground">{risk.partNumber}</td>
                  <td className="px-4 py-3 text-muted-foreground">{risk.partDescription || "-"}</td>
                  <td className="tabular px-4 py-3 text-right text-foreground">
                    {risk.riskScore.toFixed(0)} / 100
                  </td>
                  <td className="px-4 py-3">
                    <span
                      className={cn(
                        "inline-flex items-center rounded-full px-2 py-0.5 text-xs font-medium border",
                        getRiskLevelColor(risk.riskLevel),
                      )}
                    >
                      {getRiskLevelLabel(risk.riskLevel)}
                    </span>
                  </td>
                  <td className="px-4 py-3 text-muted-foreground">
                    {risk.factors && risk.factors.length > 0 ? getFactorLabel(risk.factors[0]?.name ?? "") : "-"}
                  </td>
                  <td className="px-4 py-3">
                    <Button
                      variant="ghost"
                      size="sm"
                      onClick={() =>
                        setExpandedRow(expandedRow === risk.partNumber ? null : risk.partNumber)
                      }
                    >
                      {expandedRow === risk.partNumber ? "Hide" : "Details"}
                    </Button>
                  </td>
                </tr>
                {expandedRow === risk.partNumber && (
                  <tr className="bg-surface">
                    <td colSpan={6} className="px-4 py-4">
                      <div className="space-y-4">
                        {/* Production & Stock Overview */}
                        <div>
                          <h4 className="font-medium text-foreground mb-3">
                            Production & Stock Overview
                          </h4>
                          <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3">
                            <div className="bg-background border rounded-lg p-3">
                              <div className="text-[11px] uppercase tracking-wider text-muted-foreground mb-1">
                                Current Stock
                              </div>
                              <div className="text-sm font-semibold text-foreground tabular">
                                {risk.currentStock !== null
                                  ? formatNumber(risk.currentStock)
                                  : "N/A"}
                              </div>
                            </div>
                            <div className="bg-background border rounded-lg p-3">
                              <div className="text-[11px] uppercase tracking-wider text-muted-foreground mb-1">
                                Nominal Stock
                              </div>
                              <div className="text-sm font-semibold text-foreground tabular">
                                {risk.nominalStock !== null
                                  ? formatNumber(risk.nominalStock)
                                  : "N/A"}
                              </div>
                            </div>
                            <div className="bg-background border rounded-lg p-3">
                              <div className="text-[11px] uppercase tracking-wider text-muted-foreground mb-1">
                                Total Backlog
                              </div>
                              <div className="text-sm font-semibold text-foreground tabular">
                                {risk.totalBacklog !== null ? formatNumber(risk.totalBacklog) : "0"}
                              </div>
                            </div>
                            <div className="bg-background border rounded-lg p-3">
                              <div className="text-[11px] uppercase tracking-wider text-muted-foreground mb-1">
                                Immediate Need
                              </div>
                              <div className="text-sm font-semibold text-foreground tabular">
                                {risk.immediateNeed !== null
                                  ? formatNumber(risk.immediateNeed)
                                  : "0"}
                              </div>
                            </div>
                            <div className="bg-background border rounded-lg p-3">
                              <div className="text-[11px] uppercase tracking-wider text-muted-foreground mb-1">
                                Adjusted Need
                              </div>
                              <div className="text-sm font-semibold text-foreground tabular">
                                {risk.adjustedNeed !== null ? formatNumber(risk.adjustedNeed) : "0"}
                              </div>
                            </div>
                            <div className="bg-background border rounded-lg p-3">
                              <div className="text-[11px] uppercase tracking-wider text-muted-foreground mb-1">
                                Open Orders
                              </div>
                              <div className="text-sm font-semibold text-foreground tabular">
                                {risk.openOrdersCount !== null
                                  ? formatNumber(risk.openOrdersCount)
                                  : "0"}
                              </div>
                            </div>
                          </div>
                        </div>

                        {risk.factors.length > 0 && (
                          <div>
                            <h4 className="font-medium text-foreground mb-2">
                              Why Is This Part at Risk?
                            </h4>
                            <div className="space-y-2">
                              {risk.factors.map((factor, idx) => (
                                <div key={idx} className="bg-background border rounded-lg p-3">
                                  <div className="flex justify-between items-start">
                                    <div className="flex-1">
                                      <div className="font-medium text-foreground">
                                        {getFactorLabel(factor.name)}
                                      </div>
                                      <div className="text-sm text-muted-foreground">
                                        {getFactorDescription(factor.name, factor.description)}
                                      </div>
                                    </div>
                                    <div className="ml-4 text-right">
                                      <div className="text-sm font-medium text-foreground">
                                        +{factor.contribution?.toFixed(1)} pts
                                      </div>
                                    </div>
                                  </div>
                                </div>
                              ))}
                            </div>
                          </div>
                        )}

                        {risk.recommendations.length > 0 && (
                          <div>
                            <h4 className="font-medium text-foreground mb-2">Suggested Actions</h4>
                            <ul className="space-y-1">
                              {risk.recommendations.map((rec, idx) => (
                                <li
                                  key={idx}
                                  className="text-sm text-muted-foreground flex items-start"
                                >
                                  <span className="mr-2">•</span>
                                  <span>{rec}</span>
                                </li>
                              ))}
                            </ul>
                          </div>
                        )}
                      </div>
                    </td>
                  </tr>
                )}
              </>
            ))}
            {filteredRiskScores.length === 0 && (
              <tr className="border-t border-border">
                <td colSpan={6} className="px-4 py-10 text-center text-sm text-muted-foreground">
                  {riskScores.length === 0
                    ? "No risk data available."
                    : "No risk scores match the selected filters."}
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      {filteredRiskScores.length > 0 && (
        <div className="border-t border-border px-4 py-3 flex items-center justify-between">
          <div className="flex items-center gap-2 text-xs text-muted-foreground">
            <span>Rows per page:</span>
            <Select
              value={rowsPerPage.toString()}
              onValueChange={(value) => {
                setRowsPerPage(Number(value));
                setCurrentPage(1);
              }}
            >
              <SelectTrigger className="w-[70px] h-8">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="10">10</SelectItem>
                <SelectItem value="25">25</SelectItem>
                <SelectItem value="50">50</SelectItem>
                <SelectItem value="100">100</SelectItem>
              </SelectContent>
            </Select>
            <span className="ml-2">
              {startIndex + 1}-{Math.min(startIndex + rowsPerPage, filteredRiskScores.length)} of{" "}
              {filteredRiskScores.length}
            </span>
          </div>
          <Pagination>
            <PaginationContent>
              <PaginationItem>
                <PaginationPrevious
                  onClick={() => setCurrentPage((p) => Math.max(1, p - 1))}
                  className={cn(
                    currentPage === 1 ? "pointer-events-none opacity-50" : "cursor-pointer",
                  )}
                />
              </PaginationItem>
              {Array.from({ length: Math.min(5, totalPages) }, (_, i) => {
                const pageNum = i + 1;
                return (
                  <PaginationItem key={pageNum}>
                    <PaginationLink
                      onClick={() => setCurrentPage(pageNum)}
                      isActive={currentPage === pageNum}
                      className="cursor-pointer"
                    >
                      {pageNum}
                    </PaginationLink>
                  </PaginationItem>
                );
              })}
              {totalPages > 5 && (
                <PaginationItem>
                  <span className="px-2">...</span>
                </PaginationItem>
              )}
              {totalPages > 5 && (
                <PaginationItem>
                  <PaginationLink
                    onClick={() => setCurrentPage(totalPages)}
                    isActive={currentPage === totalPages}
                    className="cursor-pointer"
                  >
                    {totalPages}
                  </PaginationLink>
                </PaginationItem>
              )}
              <PaginationItem>
                <PaginationNext
                  onClick={() => setCurrentPage((p) => Math.min(totalPages, p + 1))}
                  className={cn(
                    currentPage === totalPages
                      ? "pointer-events-none opacity-50"
                      : "cursor-pointer",
                  )}
                />
              </PaginationItem>
            </PaginationContent>
          </Pagination>
        </div>
      )}
    </section>
  );
}
