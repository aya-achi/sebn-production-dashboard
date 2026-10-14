package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.ProductionNeedDTO;
import com.sebn.dashboard.entity.SebnPart;
import com.sebn.dashboard.entity.SebnStockSnapshot;
import com.sebn.dashboard.entity.WaoOrder;
import com.sebn.dashboard.repository.SebnPartRepository;
import com.sebn.dashboard.repository.SebnStockSnapshotRepository;
import com.sebn.dashboard.repository.WaoOrderRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for calculating immediate production needs based on backlog and stock levels.
 *
 * <p>Assumptions documented in ProductionNeedDTO:
 * <ul>
 *   <li>Open orders: status != 50 (Completed)</li>
 *   <li>Backlog: planned - reported (scrapped NOT included, per KpiCalculator)</li>
 *   <li>Latest snapshot: by date, no warehouse aggregation</li>
 *   <li>Pieces without snapshot: stock = 0, nominal = null</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductionPlanningService {

    private static final String STATUS_COMPLETED = "50";

    private final WaoOrderRepository waoOrderRepository;
    private final SebnStockSnapshotRepository stockSnapshotRepository;
    private final SebnPartRepository partRepository;

    /**
     * Calculates immediate production needs for all parts with open orders.
     *
     * @return list of production needs, ordered by adjustedNeed descending
     */
    public List<ProductionNeedDTO> calculateImmediateNeeds() {
        // Get all orders that are NOT completed (status != 50)
        List<WaoOrder> openOrders = waoOrderRepository.findAll().stream()
                .filter(order -> !STATUS_COMPLETED.equals(order.getWastat()))
                .toList();

        // Group orders by part number and calculate total backlog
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

        // Get latest snapshot per part
        List<SebnStockSnapshot> latestSnapshots = stockSnapshotRepository.findLatestSnapshotPerPart();

        // Detect ambiguity: if multiple snapshots exist for the same part on the same latest date
        Map<String, Long> snapshotCountByPart = latestSnapshots.stream()
                .collect(Collectors.groupingBy(
                        SebnStockSnapshot::getPartNumber,
                        Collectors.counting()));

        Map<String, SebnStockSnapshot> snapshotByPart = latestSnapshots.stream()
                .collect(Collectors.toMap(
                        SebnStockSnapshot::getPartNumber,
                        snap -> snap,
                        (existing, replacement) -> existing)); // Keep first if duplicates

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

        // Build DTOs
        return allPartNumbers.stream()
                .map(partNumber -> {
                    SebnStockSnapshot snapshot = snapshotByPart.get(partNumber);
                    BigDecimal currentStock = snapshot != null ? snapshot.getCurrentStock() : BigDecimal.ZERO;
                    BigDecimal nominalStock = snapshot != null ? snapshot.getNominalStock() : null;
                    LocalDate lastSnapshotDate = snapshot != null ? snapshot.getSnapshotDate() : null;

                    BigDecimal totalBacklog = backlogByPart.getOrDefault(partNumber, BigDecimal.ZERO);
                    Integer openOrdersCount = openOrdersCountByPart.getOrDefault(partNumber, 0L).intValue();
                    String partDescription = partDescriptions.getOrDefault(partNumber, "");
                    Boolean stockAmbiguous = stockAmbiguousByPart.getOrDefault(partNumber, false);

                    // immediateNeed = max(0, totalBacklog - currentStock)
                    BigDecimal immediateNeed = totalBacklog.subtract(currentStock);
                    if (immediateNeed.compareTo(BigDecimal.ZERO) < 0) {
                        immediateNeed = BigDecimal.ZERO;
                    }

                    // adjustedNeed = if nominalStock defined: max(immediateNeed, nominalStock - currentStock, 0)
                    // else: immediateNeed
                    BigDecimal adjustedNeed;
                    if (nominalStock != null) {
                        BigDecimal nominalGap = nominalStock.subtract(currentStock);
                        if (nominalGap.compareTo(BigDecimal.ZERO) < 0) {
                            nominalGap = BigDecimal.ZERO;
                        }
                        adjustedNeed = immediateNeed.max(nominalGap);
                    } else {
                        adjustedNeed = immediateNeed;
                    }

                    return ProductionNeedDTO.builder()
                            .partNumber(partNumber)
                            .partDescription(partDescription)
                            .currentStock(currentStock)
                            .nominalStock(nominalStock)
                            .totalBacklog(totalBacklog)
                            .immediateNeed(immediateNeed)
                            .adjustedNeed(adjustedNeed)
                            .openOrdersCount(openOrdersCount)
                            .lastSnapshotDate(lastSnapshotDate)
                            .stockAmbiguous(stockAmbiguous)
                            .build();
                })
                .sorted((a, b) -> b.getAdjustedNeed().compareTo(a.getAdjustedNeed()))
                .toList();
    }
}
