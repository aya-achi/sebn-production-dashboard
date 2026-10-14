package com.sebn.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockSnapshotDTO {

    private Long id;
    private String partNumber;
    private String partDescription;
    private LocalDate snapshotDate;
    private String warehouseCode;
    private BigDecimal currentStock;
    private BigDecimal nominalStock;
    private String source;
    private java.time.LocalDateTime importedAt;
}
