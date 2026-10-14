/** Response item from GET /api/risk/analysis */
export interface RiskFactorDTO {
  name: string;
  value: number | null;
  contribution: number | null;
  description: string;
}

export interface RiskScoreDTO {
  partNumber: string;
  partDescription: string;
  riskScore: number;
  riskLevel: "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
  factors: RiskFactorDTO[];
  recommendations: string[];
  warning: string | null;
  // Production & Stock Details
  currentStock: number | null;
  nominalStock: number | null;
  totalBacklog: number | null;
  immediateNeed: number | null;
  adjustedNeed: number | null;
  openOrdersCount: number | null;
}

export interface RiskScore {
  partNumber: string;
  partDescription: string;
  riskScore: number;
  riskLevel: "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";
  factors: RiskFactor[];
  recommendations: string[];
  warning: string | null;
  // Production & Stock Details
  currentStock: number | null;
  nominalStock: number | null;
  totalBacklog: number | null;
  immediateNeed: number | null;
  adjustedNeed: number | null;
  openOrdersCount: number | null;
}

export interface RiskFactor {
  name: string;
  value: number | null;
  contribution: number | null;
  description: string;
}

export function mapRiskFactorFromDto(dto: RiskFactorDTO): RiskFactor {
  return {
    name: dto.name,
    value: dto.value,
    contribution: dto.contribution,
    description: dto.description,
  };
}

export function mapRiskScoreFromDto(dto: RiskScoreDTO): RiskScore {
  return {
    partNumber: dto.partNumber,
    partDescription: dto.partDescription,
    riskScore: dto.riskScore,
    riskLevel: dto.riskLevel,
    factors: dto.factors.map(mapRiskFactorFromDto),
    recommendations: dto.recommendations,
    warning: dto.warning,
    currentStock: dto.currentStock,
    nominalStock: dto.nominalStock,
    totalBacklog: dto.totalBacklog,
    immediateNeed: dto.immediateNeed,
    adjustedNeed: dto.adjustedNeed,
    openOrdersCount: dto.openOrdersCount,
  };
}

export function mapRiskScoresFromDto(dtos: RiskScoreDTO[]): RiskScore[] {
  return dtos.map(mapRiskScoreFromDto);
}
