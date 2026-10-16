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
import type { StockSnapshot } from "@/types/stock";
import { formatNumber } from "@/lib/format";
import { cn } from "@/lib/utils";

interface StockSnapshotsTableProps {
  snapshots: StockSnapshot[];
  isLoading?: boolean;
  onRefresh?: () => void;
}

export function StockSnapshotsTable({ snapshots, isLoading, onRefresh }: StockSnapshotsTableProps) {
  const [partNumberFilter, setPartNumberFilter] = useState("");
  const [statusFilter, setStatusFilter] = useState<"all" | "below_nominal" | "ok">("all");
  const [currentPage, setCurrentPage] = useState(1);
  const [rowsPerPage, setRowsPerPage] = useState(25);

  const filteredSnapshots = useMemo(() => {
    return snapshots.filter((snap) => {
      const matchesPart =
        !partNumberFilter || snap.partNumber.toLowerCase().includes(partNumberFilter.toLowerCase());

      let matchesStatus = true;
      if (statusFilter === "below_nominal") {
        matchesStatus = snap.nominalStock !== null && snap.currentStock < snap.nominalStock;
      } else if (statusFilter === "ok") {
        matchesStatus = snap.nominalStock !== null && snap.currentStock >= snap.nominalStock;
      }

      return matchesPart && matchesStatus;
    });
  }, [snapshots, partNumberFilter, statusFilter]);

  // Reset to page 1 when filters change
  const handleFilterChange = (setter: (value: string) => void, value: string) => {
    setter(value);
    setCurrentPage(1);
  };

  const handleStatusFilterChange = (value: "all" | "below_nominal" | "ok") => {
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
  const totalPages = Math.ceil(filteredSnapshots.length / rowsPerPage);
  const startIndex = (currentPage - 1) * rowsPerPage;
  const endIndex = startIndex + rowsPerPage;
  const paginatedSnapshots = filteredSnapshots.slice(startIndex, endIndex);

  // Calculate synthetic indicators
  const totalReferences = snapshots.length;
  const belowNominalCount = snapshots.filter(
    (s) => s.nominalStock !== null && s.currentStock < s.nominalStock,
  ).length;
  const okCount = snapshots.filter(
    (s) => s.nominalStock !== null && s.currentStock >= s.nominalStock,
  ).length;

  return (
    <section className="panel overflow-hidden">
      <div className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-4 border-b border-border px-4 py-3.5 sm:flex sm:justify-between">
        <div className="min-w-0">
          <h2 className="truncate text-sm font-semibold tracking-tight text-foreground">
            Stock Snapshots
          </h2>
          <p className="mt-0.5 text-xs text-muted-foreground">
            {formatNumber(totalReferences)} references • {formatNumber(belowNominalCount)} below
            nominal • {formatNumber(okCount)} OK
          </p>
        </div>
        <span className="tabular shrink-0 rounded border border-border bg-muted px-2 py-1 text-xs text-muted-foreground">
          {formatNumber(filteredSnapshots.length)} filtered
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
              <SelectItem value="ok">OK</SelectItem>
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
        <table className="w-full min-w-[600px] border-collapse text-sm">
          <thead>
            <tr className="bg-surface text-left text-[11px] uppercase tracking-wider text-muted-foreground">
              <th className="px-4 py-2.5 font-semibold">Part Number</th>
              <th className="px-4 py-2.5 font-semibold">Description</th>
              <th className="px-4 py-2.5 text-right font-semibold">Current Stock</th>
              <th className="px-4 py-2.5 text-right font-semibold">Nominal Stock</th>
              <th className="px-4 py-2.5 font-semibold">Status</th>
            </tr>
          </thead>
          <tbody>
            {paginatedSnapshots.map((snap) => {
              const isBelowNominal =
                snap.nominalStock !== null && snap.currentStock < snap.nominalStock;
              const isNominalNull = snap.nominalStock === null;

              return (
                <tr
                  key={snap.id}
                  className="border-t border-border transition-colors hover:bg-surface"
                >
                  <td className="px-4 py-3 font-medium text-foreground">{snap.partNumber}</td>
                  <td className="px-4 py-3 text-muted-foreground">{snap.partDescription || "-"}</td>
                  <td className="tabular px-4 py-3 text-right text-foreground">
                    {formatNumber(snap.currentStock)}
                  </td>
                  <td className="tabular px-4 py-3 text-right">
                    {isNominalNull ? (
                      <span className="text-muted-foreground text-xs">Non défini</span>
                    ) : (
                      <span
                        className={cn(
                          "tabular font-semibold",
                          isBelowNominal ? "text-critical" : "text-foreground",
                        )}
                      >
                        {snap.nominalStock != null ? formatNumber(snap.nominalStock) : "—"}
                      </span>
                    )}
                  </td>
                  <td className="px-4 py-3">
                    {isNominalNull ? (
                      <span className="inline-flex items-center rounded-full bg-muted px-2 py-0.5 text-xs text-muted-foreground">
                        N/A
                      </span>
                    ) : isBelowNominal ? (
                      <span className="inline-flex items-center rounded-full bg-critical-soft px-2 py-0.5 text-xs text-critical font-medium">
                        Below Nominal
                      </span>
                    ) : (
                      <span className="inline-flex items-center rounded-full bg-success-soft px-2 py-0.5 text-xs text-success font-medium">
                        OK
                      </span>
                    )}
                  </td>
                </tr>
              );
            })}
            {filteredSnapshots.length === 0 && (
              <tr className="border-t border-border">
                <td colSpan={5} className="px-4 py-10 text-center text-sm text-muted-foreground">
                  {snapshots.length === 0
                    ? "No stock snapshots available."
                    : "No stock snapshots match the selected filters."}
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      {filteredSnapshots.length > 0 && (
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
              {startIndex + 1}-{Math.min(endIndex, filteredSnapshots.length)} of{" "}
              {filteredSnapshots.length}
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
