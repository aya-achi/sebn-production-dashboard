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
import { Search, X } from "lucide-react";
import {
  Pagination,
  PaginationContent,
  PaginationItem,
  PaginationLink,
  PaginationNext,
  PaginationPrevious,
} from "@/components/ui/pagination";
import type { ProductionNeed } from "@/types/production";
import { formatNumber } from "@/lib/format";
import { cn } from "@/lib/utils";

interface ProductionNeedsTableProps {
  needs: ProductionNeed[];
  isLoading?: boolean;
  onRefresh?: () => void;
}

export function ProductionNeedsTable({ needs, isLoading, onRefresh }: ProductionNeedsTableProps) {
  const [partNumberFilter, setPartNumberFilter] = useState("");
  const [statusFilter, setStatusFilter] = useState<"all" | "below_nominal" | "no_need">("all");
  const [currentPage, setCurrentPage] = useState(1);
  const [rowsPerPage, setRowsPerPage] = useState(25);

  const filteredNeeds = useMemo(() => {
    let filtered = needs.filter((need) => {
      const matchesPart =
        !partNumberFilter || need.partNumber.toLowerCase().includes(partNumberFilter.toLowerCase());
      return matchesPart;
    });

    // Apply status filter
    if (statusFilter === "below_nominal") {
      filtered = filtered.filter((n) => n.nominalStock !== null && n.currentStock < n.nominalStock);
    } else if (statusFilter === "no_need") {
      filtered = filtered.filter(
        (n) => n.nominalStock !== null && n.currentStock >= n.nominalStock,
      );
    }

    return filtered;
  }, [needs, partNumberFilter, statusFilter]);

  // Reset to page 1 when filters change
  const handleFilterChange = (setter: (value: string) => void, value: string) => {
    setter(value);
    setCurrentPage(1);
  };

  const handleStatusFilterChange = (value: "all" | "below_nominal" | "no_need") => {
    setStatusFilter(value);
    setCurrentPage(1);
  };

  const clearFilters = () => {
    setPartNumberFilter("");
    setStatusFilter("all");
    setCurrentPage(1);
  };

  const hasFilters = partNumberFilter || statusFilter !== "all";

  // Calculate pagination
  const totalPages = Math.ceil(filteredNeeds.length / rowsPerPage);
  const startIndex = (currentPage - 1) * rowsPerPage;
  const endIndex = startIndex + rowsPerPage;
  const paginatedNeeds = filteredNeeds.slice(startIndex, endIndex);

  return (
    <section className="panel overflow-hidden">
      <div className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-4 border-b border-border px-4 py-3.5 sm:flex sm:justify-between">
        <div className="min-w-0">
          <h2 className="truncate text-sm font-semibold tracking-tight text-foreground">
            Production Needs
          </h2>
          <p className="mt-0.5 text-xs text-muted-foreground">
            Production needs based on backlog and stock levels
          </p>
        </div>
        <span className="tabular shrink-0 rounded border border-border bg-muted px-2 py-1 text-xs text-muted-foreground">
          {formatNumber(filteredNeeds.length)} parts
        </span>
      </div>

      <div className="border-b border-border px-4 py-3">
        <div className="flex flex-wrap gap-2">
          <div className="relative flex-1 min-w-[150px]">
            <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
            <Input
              placeholder="Part number..."
              value={partNumberFilter}
              onChange={(e) => handleFilterChange(setPartNumberFilter, e.target.value)}
              className="pl-8 h-9 text-sm"
            />
          </div>
          <Select value={statusFilter} onValueChange={handleStatusFilterChange}>
            <SelectTrigger className="w-[140px] h-9 text-sm">
              <SelectValue placeholder="Status" />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value="all">All Status</SelectItem>
              <SelectItem value="below_nominal">Below Nominal</SelectItem>
              <SelectItem value="no_need">No Need</SelectItem>
            </SelectContent>
          </Select>
          {hasFilters && (
            <Button type="button" variant="ghost" size="sm" onClick={clearFilters} className="h-9">
              <X className="h-4 w-4 mr-1" />
              Clear
            </Button>
          )}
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
        <table className="w-full min-w-[800px] border-collapse text-sm">
          <thead>
            <tr className="bg-surface text-left text-[11px] uppercase tracking-wider text-muted-foreground">
              <th className="px-4 py-2.5 font-semibold">Part Number</th>
              <th className="px-4 py-2.5 font-semibold">Description</th>
              <th className="px-4 py-2.5 text-right font-semibold">Current Stock</th>
              <th className="px-4 py-2.5 text-right font-semibold">Nominal Stock</th>
              <th className="px-4 py-2.5 text-right font-semibold">Backlog</th>
              <th className="px-4 py-2.5 text-right font-semibold">Immediate Need</th>
              <th className="px-4 py-2.5 text-right font-semibold">Adjusted Need</th>
            </tr>
          </thead>
          <tbody>
            {paginatedNeeds.map((need) => {
              const hasNominalStock = need.nominalStock !== null;
              const isBelowNominal =
                hasNominalStock && need.currentStock < (need.nominalStock ?? 0);
              const hasAdjustedNeed = need.adjustedNeed > 0;

              return (
                <tr
                  key={need.partNumber}
                  className="border-t border-border transition-colors hover:bg-surface"
                >
                  <td className="px-4 py-3 font-medium text-foreground">{need.partNumber}</td>
                  <td className="px-4 py-3 text-muted-foreground">{need.partDescription || "-"}</td>
                  <td className="tabular px-4 py-3 text-right text-foreground">
                    {formatNumber(need.currentStock)}
                  </td>
                  <td className="tabular px-4 py-3 text-right">
                    {hasNominalStock ? (
                      <span
                        className={cn(
                          "tabular font-semibold",
                          isBelowNominal ? "text-critical" : "text-foreground",
                        )}
                      >
                        {formatNumber(need.nominalStock ?? 0)}
                      </span>
                    ) : (
                      <span className="text-muted-foreground text-xs">Non défini</span>
                    )}
                  </td>
                  <td className="tabular px-4 py-3 text-right text-foreground">
                    {formatNumber(need.totalBacklog)}
                  </td>
                  <td className="tabular px-4 py-3 text-right">
                    <span
                      className={cn(
                        "tabular font-semibold",
                        need.immediateNeed > 0 ? "text-critical" : "text-muted-foreground",
                      )}
                    >
                      {formatNumber(need.immediateNeed)}
                    </span>
                  </td>
                  <td className="tabular px-4 py-3 text-right">
                    <span
                      className={cn(
                        "tabular font-semibold",
                        hasAdjustedNeed ? "text-warning" : "text-muted-foreground",
                      )}
                    >
                      {formatNumber(need.adjustedNeed)}
                    </span>
                  </td>
                </tr>
              );
            })}
            {filteredNeeds.length === 0 && (
              <tr className="border-t border-border">
                <td colSpan={7} className="px-4 py-10 text-center text-sm text-muted-foreground">
                  {needs.length === 0
                    ? "No production needs available. This may indicate no open orders exist."
                    : "No production needs match the selected filters."}
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      {filteredNeeds.length > 0 && (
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
                <SelectItem value="25">25</SelectItem>
                <SelectItem value="50">50</SelectItem>
                <SelectItem value="100">100</SelectItem>
              </SelectContent>
            </Select>
            <span className="ml-2">
              {startIndex + 1}-{Math.min(endIndex, filteredNeeds.length)} of {filteredNeeds.length}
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
