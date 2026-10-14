import { ApiError, API_BASE_URL, API_ERROR_MESSAGE } from "@/services/api";
import {
  mapProductionNeedsFromDto,
  type ProductionNeed,
  type ProductionNeedDTO,
} from "@/types/production";

/** GET /api/production/needs — returns immediate production needs for all parts with open orders. */
export async function getProductionNeeds(): Promise<ProductionNeed[]> {
  const url = `${API_BASE_URL}/production/needs`;

  let response: Response;
  try {
    response = await fetch(url);
  } catch {
    throw new ApiError(API_ERROR_MESSAGE);
  }

  if (!response.ok) {
    throw new ApiError(API_ERROR_MESSAGE, response.status);
  }

  const data = (await response.json()) as ProductionNeedDTO[];
  return mapProductionNeedsFromDto(data);
}
