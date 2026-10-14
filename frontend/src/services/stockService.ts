import { ApiError, API_BASE_URL, API_ERROR_MESSAGE } from "@/services/api";
import { mapStockSnapshotsFromDto, type StockSnapshot, type StockSnapshotDTO } from "@/types/stock";

export interface StockSnapshotsFilters {
  partNumber?: string;
  snapshotDate?: string;
  warehouseCode?: string;
}

/** GET /api/stock/snapshots — optional filters: partNumber, snapshotDate, warehouseCode. */
export async function getStockSnapshots(
  filters: StockSnapshotsFilters = {},
): Promise<StockSnapshot[]> {
  const params = new URLSearchParams();

  if (filters.partNumber) params.set("partNumber", filters.partNumber);
  if (filters.snapshotDate) params.set("snapshotDate", filters.snapshotDate);
  if (filters.warehouseCode) params.set("warehouseCode", filters.warehouseCode);

  const query = params.toString();
  const url = `${API_BASE_URL}/stock/snapshots${query ? `?${query}` : ""}`;

  let response: Response;
  try {
    response = await fetch(url);
  } catch {
    throw new ApiError(API_ERROR_MESSAGE);
  }

  if (!response.ok) {
    throw new ApiError(API_ERROR_MESSAGE, response.status);
  }

  const data = (await response.json()) as StockSnapshotDTO[];
  return mapStockSnapshotsFromDto(data);
}
