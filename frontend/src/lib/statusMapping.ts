import type { OrderStatus } from "@/types/order";

/**
 * Canonical status mapping for WASTAT codes.
 *
 * Business definition (authoritative):
 *   10 = New
 *   15 = Transferred
 *   30 = In Progress
 *   50 = Completed
 *
 * Any code not in this table is mapped to "UNKNOWN" so it is never
 * silently misclassified as a known status.
 */

/** Human-readable labels shown in the UI (never raw backend codes). */
export const STATUS_LABELS: Record<OrderStatus, string> = {
  NEW: "New",
  TRANSFERRED: "Transferred",
  IN_PROGRESS: "In Progress",
  COMPLETED: "Completed",
  UNKNOWN: "Unknown",
};

/** Backend WASTAT code → UI OrderStatus */
const API_STATUS_TO_UI: Record<string, OrderStatus> = {
  "10": "NEW",
  "15": "TRANSFERRED",
  "30": "IN_PROGRESS",
  "50": "COMPLETED",
};

/** UI OrderStatus → backend WASTAT code */
const UI_STATUS_TO_API: Record<Exclude<OrderStatus, "UNKNOWN">, string> = {
  NEW: "10",
  TRANSFERRED: "15",
  IN_PROGRESS: "30",
  COMPLETED: "50",
};

export function toApiDate(date: string): string | undefined {
  const trimmed = date.trim();
  if (!trimmed) return undefined;
  return trimmed.replace(/-/g, "");
}

export function fromApiDate(date: string): string {
  if (/^\d{8}$/.test(date)) {
    return `${date.slice(0, 4)}-${date.slice(4, 6)}-${date.slice(6, 8)}`;
  }
  return date;
}

/**
 * Converts a UI OrderStatus to the backend WASTAT code for filter requests.
 * Returns undefined for "ALL" and "UNKNOWN" (both mean "no status filter").
 */
export function toApiStatus(status: OrderStatus | "ALL"): string | undefined {
  if (status === "ALL" || status === "UNKNOWN") return undefined;
  return UI_STATUS_TO_API[status];
}

/**
 * Converts a raw WASTAT code from the API to a typed OrderStatus.
 * Returns "UNKNOWN" for any unrecognised code — never silently
 * re-assigns an unknown code to a known category.
 */
export function fromApiStatus(status: string): OrderStatus {
  return API_STATUS_TO_UI[status] ?? "UNKNOWN";
}

export function getStatusLabel(status: OrderStatus): string {
  return STATUS_LABELS[status];
}
