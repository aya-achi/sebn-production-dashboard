package com.sebn.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * DTO representing immediate production needs for a part.
 *
 * <p>Business rules and assumptions:
 * <ul>
 *   <li>totalBacklog: Sum of (planned - reported) for orders with status != 50 (Completed).
 *       Scrapped quantities are NOT included in backlog calculation (consistent with KpiCalculator).</li>
 *   <li>currentStock: From the latest snapshot by date for the part.
 *       If multiple warehouses have snapshots on the same latest date, the first is used and stockAmbiguous = true.
 *       No warehouse aggregation rule exists; this is a simplification.</li>
 *   <li>immediateNeed: max(0, totalBacklog - currentStock). Represents the net need to cover backlog.</li>
 *   <li>adjustedNeed: If nominalStock is defined, max(immediateNeed, nominalStock - currentStock, 0).
 *       Represents the need to cover both backlog AND reach nominal stock target.</li>
 *   <li>Pieces without snapshot: currentStock = 0, nominalStock = null, lastSnapshotDate = null, stockAmbiguous = false.</li>
 * </ul>
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductionNeedDTO {

    private String partNumber;
    private String partDescription;
    private BigDecimal currentStock;
    private BigDecimal nominalStock;
    private BigDecimal totalBacklog;
    private BigDecimal immediateNeed;
    private BigDecimal adjustedNeed;
    private Integer openOrdersCount;
    private LocalDate lastSnapshotDate;
    private Boolean stockAmbiguous;
}
