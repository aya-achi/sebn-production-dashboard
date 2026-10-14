package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.RiskFactorDTO;
import com.sebn.dashboard.dto.RiskScoreDTO;
import com.sebn.dashboard.enums.DataOrigin;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class RuleEngine {

    // Source constants
    private static final String SYNTHETIC = "SYNTHETIC";
    private static final String REAL_VERIFIED = "REAL_VERIFIED";
    private static final String FILE_IMPORT_VERIFIED = "FILE_IMPORT_VERIFIED";
    private static final String FILE_IMPORT_UNVERIFIED = "FILE_IMPORT_UNVERIFIED";
    private static final String MANUAL = "MANUAL";
    private static final String FILE_IMPORT = "FILE_IMPORT";

    public RiskScoreDTO calculateRiskScore(
            String partNumber,
            String partDescription,
            BigDecimal totalBacklog,
            BigDecimal currentStock,
            BigDecimal nominalStock,
            Integer openOrdersCount,
            LocalDate lastSnapshotDate,
            Boolean stockAmbiguous,
            String source
    ) {
        // R1: Couverture du backlog
        double r1Score = calculateBacklogCoverageScore(totalBacklog, currentStock);
        List<RiskFactorDTO> factors = new ArrayList<>();

        if (totalBacklog != null && totalBacklog.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal effectiveStock = currentStock != null ? currentStock : BigDecimal.ZERO;
            BigDecimal immediateNeed = totalBacklog.subtract(effectiveStock);
            if (immediateNeed.compareTo(BigDecimal.ZERO) > 0) {
                double ratio = immediateNeed.divide(totalBacklog, 2, RoundingMode.HALF_UP).doubleValue();
                factors.add(RiskFactorDTO.builder()
                        .name("BACKLOG_COVERAGE")
                        .value(ratio)
                        .contribution(r1Score)
                        .description(String.format("%.0f%% of the backlog is not covered by current stock", ratio * 100))
                        .build());
            }
        }

        // R2: Écart au stock nominal
        double r2Score = calculateNominalGapScore(currentStock, nominalStock);
        if (nominalStock != null && currentStock != null && currentStock.compareTo(nominalStock) < 0) {
            double gap = nominalStock.subtract(currentStock).divide(nominalStock, 2, RoundingMode.HALF_UP).doubleValue();
            factors.add(RiskFactorDTO.builder()
                    .name("NOMINAL_GAP")
                    .value(gap)
                    .contribution(r2Score)
                    .description(String.format("Current stock is %.0f%% below the nominal target", gap * 100))
                    .build());
        }

        // R3: Complexité des ordres
        double r3Score = calculateOrdersComplexityScore(openOrdersCount);
        if (r3Score > 0) {
            factors.add(RiskFactorDTO.builder()
                    .name("ORDERS_COMPLEXITY")
                    .value((double) openOrdersCount)
                    .contribution(r3Score)
                    .description(String.format("%d open orders for this reference", openOrdersCount))
                    .build());
        }

        // R4: Qualité des données (no longer used in risk calculation)
        double r4Score = 0.0;

        // Total score
        double totalScore = r1Score + r2Score + r3Score + r4Score;
        totalScore = Math.min(totalScore, 100.0);

        // Risk level
        String riskLevel = determineRiskLevel(totalScore);

        // Recommendations
        List<String> recommendations = generateRecommendations(r1Score, r2Score, r3Score);

        // Warning (no longer displayed on Risk Analysis page)
        String warning = null;

        // Calculate immediateNeed and adjustedNeed for display
        BigDecimal effectiveStock = currentStock != null ? currentStock : BigDecimal.ZERO;
        BigDecimal immediateNeed = totalBacklog != null ? totalBacklog.subtract(effectiveStock) : BigDecimal.ZERO;
        if (immediateNeed.compareTo(BigDecimal.ZERO) < 0) {
            immediateNeed = BigDecimal.ZERO;
        }

        BigDecimal adjustedNeed;
        if (nominalStock != null) {
            BigDecimal nominalGap = nominalStock.subtract(effectiveStock);
            if (nominalGap.compareTo(BigDecimal.ZERO) < 0) {
                nominalGap = BigDecimal.ZERO;
            }
            adjustedNeed = immediateNeed.max(nominalGap);
        } else {
            adjustedNeed = immediateNeed;
        }

        return RiskScoreDTO.builder()
                .partNumber(partNumber)
                .partDescription(partDescription)
                .riskScore(totalScore)
                .riskLevel(riskLevel)
                .factors(factors)
                .recommendations(recommendations)
                .warning(warning)
                .currentStock(currentStock)
                .nominalStock(nominalStock)
                .totalBacklog(totalBacklog)
                .immediateNeed(immediateNeed)
                .adjustedNeed(adjustedNeed)
                .openOrdersCount(openOrdersCount)
                .build();
    }

    private double calculateBacklogCoverageScore(BigDecimal backlog, BigDecimal currentStock) {
        if (backlog == null || backlog.compareTo(BigDecimal.ZERO) == 0) {
            return 0.0;
        }
        BigDecimal effectiveStock = currentStock != null ? currentStock : BigDecimal.ZERO;
        BigDecimal immediateNeed = backlog.subtract(effectiveStock);
        if (immediateNeed.compareTo(BigDecimal.ZERO) <= 0) {
            return 0.0;
        }
        double ratio = immediateNeed.divide(backlog, 2, RoundingMode.HALF_UP).doubleValue();
        return Math.min(ratio * 30, 30.0);
    }

    private double calculateNominalGapScore(BigDecimal currentStock, BigDecimal nominalStock) {
        if (nominalStock == null || nominalStock.compareTo(BigDecimal.ZERO) == 0) {
            return 0.0;
        }
        if (currentStock == null) {
            currentStock = BigDecimal.ZERO;
        }
        if (currentStock.compareTo(nominalStock) >= 0) {
            return 0.0;
        }
        BigDecimal gap = nominalStock.subtract(currentStock);
        double ratio = gap.divide(nominalStock, 2, RoundingMode.HALF_UP).doubleValue();
        return Math.min(ratio * 20, 20.0);
    }

    private double calculateOrdersComplexityScore(Integer openOrdersCount) {
        if (openOrdersCount == null || openOrdersCount <= 5) {
            return 0.0;
        } else if (openOrdersCount <= 10) {
            return 10.0;
        } else if (openOrdersCount <= 20) {
            return 20.0;
        } else {
            return 25.0;
        }
    }



    private String determineRiskLevel(double score) {
        if (score <= 25) {
            return "LOW";
        } else if (score <= 50) {
            return "MEDIUM";
        } else if (score <= 75) {
            return "HIGH";
        } else {
            return "CRITICAL";
        }
    }

    private List<String> generateRecommendations(double r1, double r2, double r3) {
        List<String> recommendations = new ArrayList<>();

        if (r1 > 20) {
            recommendations.add("Review production priorities to address the outstanding backlog");
        } else if (r1 > 10) {
            recommendations.add("Plan production to cover the immediate need");
        }

        if (r2 > 10) {
            recommendations.add("Evaluate replenishment needs to reach the nominal stock level");
        }

        if (r3 == 25) {
            recommendations.add("Review the open orders associated with this part");
        } else if (r3 == 20) {
            recommendations.add("Consider consolidating the open orders for this part");
        }

        return recommendations;
    }
}
