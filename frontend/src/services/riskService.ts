import { ApiError, API_BASE_URL, API_ERROR_MESSAGE } from "@/services/api";
import {
  mapRiskScoresFromDto,
  mapRiskScoreFromDto,
  type RiskScore,
  type RiskScoreDTO,
} from "@/types/risk";

export interface RiskAnalysisFilters {
  partNumber?: string;
  minRiskLevel?: number; // 0=LOW, 1=MEDIUM, 2=HIGH, 3=CRITICAL
}

/** GET /api/risk/analysis — optional filters: partNumber, minRiskLevel */
export async function getRiskAnalysis(filters: RiskAnalysisFilters = {}): Promise<RiskScore[]> {
  const params = new URLSearchParams();

  if (filters.partNumber) params.set("partNumber", filters.partNumber);
  if (filters.minRiskLevel !== undefined)
    params.set("minRiskLevel", filters.minRiskLevel.toString());

  const query = params.toString();
  const url = `${API_BASE_URL}/risk/analysis${query ? `?${query}` : ""}`;

  let response: Response;
  try {
    response = await fetch(url);
  } catch {
    throw new ApiError(API_ERROR_MESSAGE);
  }

  if (!response.ok) {
    throw new ApiError(API_ERROR_MESSAGE, response.status);
  }

  const data = (await response.json()) as RiskScoreDTO[];
  return mapRiskScoresFromDto(data);
}

/** GET /api/risk/analysis/{partNumber} */
export async function getRiskAnalysisByPart(partNumber: string): Promise<RiskScore | null> {
  const url = `${API_BASE_URL}/risk/analysis/${encodeURIComponent(partNumber)}`;

  let response: Response;
  try {
    response = await fetch(url);
  } catch {
    throw new ApiError(API_ERROR_MESSAGE);
  }

  if (!response.ok) {
    throw new ApiError(API_ERROR_MESSAGE, response.status);
  }

  const data = (await response.json()) as RiskScoreDTO;
  return mapRiskScoreFromDto(data);
}

/** GET /api/risk/top-critical/{limit} */
export async function getTopCritical(limit: number): Promise<RiskScore[]> {
  const url = `${API_BASE_URL}/risk/top-critical/${limit}`;

  let response: Response;
  try {
    response = await fetch(url);
  } catch {
    throw new ApiError(API_ERROR_MESSAGE);
  }

  if (!response.ok) {
    throw new ApiError(API_ERROR_MESSAGE, response.status);
  }

  const data = (await response.json()) as RiskScoreDTO[];
  return mapRiskScoresFromDto(data);
}
