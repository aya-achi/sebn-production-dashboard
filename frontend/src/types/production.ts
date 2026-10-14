/** Response item from GET /api/production/needs */
export interface ProductionNeedDTO {
  partNumber: string;
  partDescription: string;
  currentStock: number;
  nominalStock: number | null;
  totalBacklog: number;
  immediateNeed: number;
  adjustedNeed: number;
  openOrdersCount: number;
  lastSnapshotDate: string | null;
  stockAmbiguous: boolean;
}

export interface ProductionNeed {
  partNumber: string;
  partDescription: string;
  currentStock: number;
  nominalStock: number | null;
  totalBacklog: number;
  immediateNeed: number;
  adjustedNeed: number;
  openOrdersCount: number;
  lastSnapshotDate: string | null;
  stockAmbiguous: boolean;
}

export function mapProductionNeedFromDto(dto: ProductionNeedDTO): ProductionNeed {
  return {
    partNumber: dto.partNumber,
    partDescription: dto.partDescription,
    currentStock: dto.currentStock,
    nominalStock: dto.nominalStock,
    totalBacklog: dto.totalBacklog,
    immediateNeed: dto.immediateNeed,
    adjustedNeed: dto.adjustedNeed,
    openOrdersCount: dto.openOrdersCount,
    lastSnapshotDate: dto.lastSnapshotDate,
    stockAmbiguous: dto.stockAmbiguous,
  };
}

export function mapProductionNeedsFromDto(dtos: ProductionNeedDTO[]): ProductionNeed[] {
  return dtos.map(mapProductionNeedFromDto);
}
