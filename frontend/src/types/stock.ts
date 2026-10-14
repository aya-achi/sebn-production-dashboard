/** Response item from GET /api/stock/snapshots */
export interface StockSnapshotDTO {
  id: number;
  partNumber: string;
  partDescription: string;
  snapshotDate: string;
  warehouseCode: string;
  currentStock: number;
  nominalStock: number | null;
  source: string;
  importedAt: string;
}

export interface StockSnapshot {
  id: number;
  partNumber: string;
  partDescription: string;
  snapshotDate: string;
  warehouseCode: string;
  currentStock: number;
  nominalStock: number | null;
  source: string;
  importedAt: string;
}

export function mapStockSnapshotFromDto(dto: StockSnapshotDTO): StockSnapshot {
  return {
    id: dto.id,
    partNumber: dto.partNumber,
    partDescription: dto.partDescription,
    snapshotDate: dto.snapshotDate,
    warehouseCode: dto.warehouseCode,
    currentStock: dto.currentStock,
    nominalStock: dto.nominalStock,
    source: dto.source,
    importedAt: dto.importedAt,
  };
}

export function mapStockSnapshotsFromDto(dtos: StockSnapshotDTO[]): StockSnapshot[] {
  return dtos.map(mapStockSnapshotFromDto);
}
