package com.sebn.dashboard.dto;

import com.sebn.dashboard.enums.DataOrigin;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskScoreDTO {
    private String partNumber;
    private String partDescription;
    private Double riskScore;
    private String riskLevel;
    private List<RiskFactorDTO> factors;
    private List<String> recommendations;
    private String warning;

    // Production & Stock Details for expanded view
    private BigDecimal currentStock;
    private BigDecimal nominalStock;
    private BigDecimal totalBacklog;
    private BigDecimal immediateNeed;
    private BigDecimal adjustedNeed;
    private Integer openOrdersCount;
}
