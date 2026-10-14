import { fromApiDate, fromApiStatus } from "@/lib/statusMapping";

/**
 * Known WASTAT codes:
 *   10 = New
 *   15 = Transferred
 *   30 = In Progress
 *   50 = Completed
 *
 * "UNKNOWN" is used when a code arrives from the API that is not
 * in the above list, so the application never silently misclassifies it.
 */
export type OrderStatus = "NEW" | "TRANSFERRED" | "IN_PROGRESS" | "COMPLETED" | "UNKNOWN";

/** Response item from GET /api/orders */
export interface OrderDTO {
  orderNumber: string;
  partNumber: string;
  plannedDate: string;
  plannedQuantity: number;
  reportedQuantity: number;
  scrappedQuantity: number;
  backlog: number;
  status: string;
  progress: number;
}

export interface ProductionOrder {
  orderNumber: string;
  partNumber: string;
  plannedDate: string;
  plannedQuantity: number;
  reportedQuantity: number;
  scrappedQuantity: number;
  backlog: number;
  status: OrderStatus;
  progress: number;
}

/** Paginated response from GET /api/orders */
export interface PagedOrdersDTO {
  content: OrderDTO[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface PagedOrders {
  content: ProductionOrder[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export function mapOrderFromDto(dto: OrderDTO): ProductionOrder {
  return {
    orderNumber: dto.orderNumber,
    partNumber: dto.partNumber,
    plannedDate: fromApiDate(dto.plannedDate),
    plannedQuantity: dto.plannedQuantity,
    reportedQuantity: dto.reportedQuantity,
    scrappedQuantity: dto.scrappedQuantity,
    backlog: dto.backlog,
    status: fromApiStatus(dto.status),
    progress: dto.progress,
  };
}

export function mapPagedOrdersFromDto(dto: PagedOrdersDTO): PagedOrders {
  return {
    content: dto.content.map(mapOrderFromDto),
    page: dto.page,
    size: dto.size,
    totalElements: dto.totalElements,
    totalPages: dto.totalPages,
  };
}
