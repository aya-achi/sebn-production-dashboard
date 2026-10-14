import { fromApiStatus } from "@/lib/statusMapping";
import type { OrderStatus } from "@/types/order";

/** Response item from GET /api/dashboard/production-trend */
export interface ProductionTrendPoint {
  date: string;
  plannedQuantity: number;
  reportedQuantity: number;
}

/** Response item from GET /api/dashboard/backlog-trend */
export interface BacklogTrendPoint {
  date: string;
  plannedQuantity: number;
  reportedQuantity: number;
  dailyDifference: number;
  cumulativeBacklog: number;
}

/**
 * Response from GET /api/dashboard/data-freshness.
 *
 * latestReportedAt   – ISO-8601 local datetime built from MAX(WARMDA+WARMUZ) in the
 *                      database. Reflects the newest reporting entry in the imported
 *                      dataset. Does NOT mean the application is connected live to WAO.
 * latestOrderModificationDate – MAX(WAAEDA) in YYYYMMDD format, or null.
 * dataMode           – "IMPORTED" unless the backend is explicitly configured with
 *                      DATA_MODE=LIVE after a real WAO sync process is in place.
 */
export interface DataFreshnessResponse {
  latestReportedAt: string | null;
  latestOrderModificationDate: string | null;
  dataMode: "IMPORTED" | "LIVE" | string;
}

/** GET /api/dashboard/production-situation */
export interface ProductionSituationDTO {
  plannedQuantity: number;
  reportedQuantity: number;
  backlog: number;
  completionRate: number;
  totalOrders: number;
  overdueOrdersWithBacklog: number;
  highestBacklogPartNumber: string | null;
  latestReportingDate: string | null;
}

/** One bucket in a BacklogAgingDTO */
export interface AgingBucket {
  orderCount: number;
  backlogQuantity: number;
}

/** GET /api/dashboard/backlog-aging */
export interface BacklogAgingDTO {
  referenceDate: string | null;
  totalOrdersWithBacklog: number;
  notDue: AgingBucket;
  overdue1To3Days: AgingBucket;
  overdue4To7Days: AgingBucket;
  overdueMoreThan7Days: AgingBucket;
  unknownDueDate: AgingBucket;
}

/** One row in GET /api/dashboard/backlog-pareto */
export interface BacklogParetoRowDTO {
  partNumber: string;
  backlog: number;
  percentage: number;
  cumulativePercentage: number;
}

/** One row in GET /api/dashboard/critical-orders */
export interface CriticalOrderDTO {
  orderNumber: string;
  partNumber: string;
  plannedEndDate: string | null;
  plannedQuantity: number;
  reportedQuantity: number;
  backlog: number;
  completionRate: number;
  status: string;
  daysOverdue: number;
  overdue: boolean;
}

/** Response from GET /api/dashboard/kpis */
export interface DashboardKpiDTO {
  plannedQuantity: number;
  reportedQuantity: number;
  scrappedQuantity: number;
  backlog: number;
  completionRate: number;
}

export type DashboardKpis = DashboardKpiDTO;

/** Response item from GET /api/dashboard/status */
export interface StatusDTO {
  status: string;
  totalOrders: number;
}

export interface OrderStatusCount {
  status: OrderStatus;
  totalOrders: number;
}

/** Response item from GET /api/dashboard/top-backlog */
export interface PartBacklogDTO {
  partNumber: string;
  backlog: number;
}

export type TopBacklogPart = PartBacklogDTO;

export interface DashboardFilters {
  startDate: string;
  endDate: string;
  fromTime: string;
  toTime: string;
  status: OrderStatus | "ALL";
  partNumber: string;
}

export const defaultFilters: DashboardFilters = {
  startDate: "",
  endDate: "",
  fromTime: "",
  toTime: "",
  status: "ALL",
  partNumber: "",
};

export function mapStatusCountFromDto(dto: StatusDTO): OrderStatusCount {
  return {
    status: fromApiStatus(dto.status),
    totalOrders: dto.totalOrders,
  };
}
