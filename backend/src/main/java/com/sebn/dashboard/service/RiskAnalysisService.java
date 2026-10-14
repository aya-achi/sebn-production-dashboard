package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.RiskScoreDTO;
import com.sebn.dashboard.entity.SebnPart;
import com.sebn.dashboard.entity.SebnStockSnapshot;
import com.sebn.dashboard.entity.WaoOrder;
import com.sebn.dashboard.repository.SebnPartRepository;
import com.sebn.dashboard.repository.SebnStockSnapshotRepository;
import com.sebn.dashboard.repository.WaoOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RiskAnalysisService {

    private static final String STATUS_COMPLETED = "50";

    private final WaoOrderRepository waoOrderRepository;
    private final SebnStockSnapshotRepository stockSnapshotRepository;
    private final SebnPartRepository partRepository;
    private final RuleEngine ruleEngine;

    public List<RiskScoreDTO> analyzeAllParts() {
        return analyzeParts(null, null);
    }

    public List<RiskScoreDTO> analyzeParts(String partNumber, Integer minRiskLevel) {
        // Get all open orders
        List<WaoOrder> openOrders = waoOrderRepository.findAll().stream()
                .filter(order -> !STATUS_COMPLETED.equals(order.getWastat()))
                .toList();

        // Group by part number
        Map<String, BigDecimal> backlogByPart = openOrders.stream()
                .collect(Collectors.groupingBy(
                        WaoOrder::getWatenr,
                        Collectors.reducing(
                                BigDecimal.ZERO,
                                order -> KpiCalculator.backlog(order.getWaurmg(), order.getWagfmg()),
                                BigDecimal::add)));

        Map<String, Long> openOrdersCountByPart = openOrders.stream()
                .collect(Collectors.groupingBy(
                        WaoOrder::getWatenr,
                        Collectors.counting()));

        // Get latest snapshots
        List<SebnStockSnapshot> latestSnapshots = stockSnapshotRepository.findLatestSnapshotPerPart();

        Map<String, Long> snapshotCountByPart = latestSnapshots.stream()
                .collect(Collectors.groupingBy(
                        SebnStockSnapshot::getPartNumber,
                        Collectors.counting()));

        Map<String, SebnStockSnapshot> snapshotByPart = latestSnapshots.stream()
                .collect(Collectors.toMap(
                        SebnStockSnapshot::getPartNumber,
                        snap -> snap,
                        (existing, replacement) -> existing));

        Map<String, Boolean> stockAmbiguousByPart = snapshotCountByPart.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue() > 1));

        // Get part descriptions
        List<String> allPartNumbers = backlogByPart.keySet().stream().toList();
        Map<String, String> partDescriptions = partRepository.findAllById(allPartNumbers)
                .stream()
                .collect(Collectors.toMap(
                        SebnPart::getPartNumber,
                        part -> part.getDescription() != null ? part.getDescription() : ""));

        // Calculate risk scores
        List<RiskScoreDTO> riskScores = allPartNumbers.stream()
                .map(pn -> {
                    SebnStockSnapshot snapshot = snapshotByPart.get(pn);
                    BigDecimal currentStock = snapshot != null ? snapshot.getCurrentStock() : BigDecimal.ZERO;
                    BigDecimal nominalStock = snapshot != null ? snapshot.getNominalStock() : null;
                    java.time.LocalDate lastSnapshotDate = snapshot != null ? snapshot.getSnapshotDate() : null;
                    Boolean stockAmbiguous = stockAmbiguousByPart.getOrDefault(pn, false);
                    String source = snapshot != null ? snapshot.getSource() : null;

                    BigDecimal totalBacklog = backlogByPart.getOrDefault(pn, BigDecimal.ZERO);
                    Integer openOrdersCount = openOrdersCountByPart.getOrDefault(pn, 0L).intValue();
                    String partDescription = partDescriptions.getOrDefault(pn, "");

                    return ruleEngine.calculateRiskScore(
                            pn,
                            partDescription,
                            totalBacklog,
                            currentStock,
                            nominalStock,
                            openOrdersCount,
                            lastSnapshotDate,
                            stockAmbiguous,
                            source
                    );
                })
                .toList();

        // Apply filters
        if (partNumber != null) {
            riskScores = riskScores.stream()
                    .filter(rs -> rs.getPartNumber().equals(partNumber))
                    .toList();
        }

        if (minRiskLevel != null) {
            riskScores = riskScores.stream()
                    .filter(rs -> getRiskLevelValue(rs.getRiskLevel()) >= minRiskLevel)
                    .toList();
        }

        // Sort by score descending
        return riskScores.stream()
                .sorted((a, b) -> Double.compare(b.getRiskScore(), a.getRiskScore()))
                .toList();
    }

    public RiskScoreDTO analyzePart(String partNumber) {
        List<RiskScoreDTO> results = analyzeParts(partNumber, null);
        return results.isEmpty() ? null : results.get(0);
    }

    private int getRiskLevelValue(String riskLevel) {
        return switch (riskLevel) {
            case "LOW" -> 0;
            case "MEDIUM" -> 1;
            case "HIGH" -> 2;
            case "CRITICAL" -> 3;
            default -> 0;
        };
    }
}
