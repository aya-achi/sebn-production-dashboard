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
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductionPlanningServiceTest {

    @Mock
    WaoOrderRepository waoOrderRepository;

    @Mock
    SebnStockSnapshotRepository stockSnapshotRepository;

    @Mock
    SebnPartRepository partRepository;

    @InjectMocks
    ProductionPlanningService productionPlanningService;

    @Test
    void calculateImmediateNeeds_withOpenOrderAndStock_calculatesCorrectly() {
        // Setup: Open order with backlog, stock available
        WaoOrder openOrder = new WaoOrder();
        openOrder.setWaaunr("ORD-1");
        openOrder.setWatenr("PN-1");
        openOrder.setWastat("30"); // In Progress (not completed)
        openOrder.setWaurmg(new BigDecimal("100"));
        openOrder.setWagfmg(new BigDecimal("60")); // Backlog = 40

        SebnStockSnapshot snapshot = new SebnStockSnapshot();
        snapshot.setPartNumber("PN-1");
        snapshot.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot.setCurrentStock(new BigDecimal("20"));
        snapshot.setNominalStock(new BigDecimal("50"));

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("Test Part");

        when(waoOrderRepository.findAll()).thenReturn(List.of(openOrder));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of(snapshot));
        when(partRepository.findAllById(anyList())).thenReturn(List.of(part));

        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        assertThat(result).hasSize(1);
        ProductionNeedDTO need = result.get(0);
        assertThat(need.getPartNumber()).isEqualTo("PN-1");
        assertThat(need.getTotalBacklog()).isEqualByComparingTo("40"); // 100 - 60
        assertThat(need.getCurrentStock()).isEqualByComparingTo("20");
        assertThat(need.getImmediateNeed()).isEqualByComparingTo("20"); // max(0, 40 - 20)
        assertThat(need.getAdjustedNeed()).isEqualByComparingTo("30"); // max(20, 50 - 20)
        assertThat(need.getOpenOrdersCount()).isEqualTo(1);
    }

    @Test
    void calculateImmediateNeeds_withCompletedOrder_excludesFromCalculation() {
        // Completed orders (status = 50) should be excluded
        WaoOrder completedOrder = new WaoOrder();
        completedOrder.setWaaunr("ORD-1");
        completedOrder.setWatenr("PN-1");
        completedOrder.setWastat("50"); // Completed
        completedOrder.setWaurmg(new BigDecimal("100"));
        completedOrder.setWagfmg(new BigDecimal("60"));

        when(waoOrderRepository.findAll()).thenReturn(List.of(completedOrder));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of());
        when(partRepository.findAllById(anyList())).thenReturn(List.of());

        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        assertThat(result).isEmpty();
    }

    @Test
    void calculateImmediateNeeds_withoutSnapshot_usesZeroStock() {
        // Part with open order but no snapshot
        WaoOrder openOrder = new WaoOrder();
        openOrder.setWaaunr("ORD-1");
        openOrder.setWatenr("PN-1");
        openOrder.setWastat("30");
        openOrder.setWaurmg(new BigDecimal("100"));
        openOrder.setWagfmg(new BigDecimal("60"));

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("Test Part");

        when(waoOrderRepository.findAll()).thenReturn(List.of(openOrder));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of());
        when(partRepository.findAllById(anyList())).thenReturn(List.of(part));

        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        assertThat(result).hasSize(1);
        ProductionNeedDTO need = result.get(0);
        assertThat(need.getCurrentStock()).isEqualByComparingTo("0");
        assertThat(need.getNominalStock()).isNull();
        assertThat(need.getLastSnapshotDate()).isNull();
        assertThat(need.getImmediateNeed()).isEqualByComparingTo("40"); // max(0, 40 - 0)
        assertThat(need.getAdjustedNeed()).isEqualByComparingTo("40"); // no nominal stock
    }

    @Test
    void calculateImmediateNeeds_withNullNominalStock_usesImmediateNeed() {
        WaoOrder openOrder = new WaoOrder();
        openOrder.setWaaunr("ORD-1");
        openOrder.setWatenr("PN-1");
        openOrder.setWastat("30");
        openOrder.setWaurmg(new BigDecimal("100"));
        openOrder.setWagfmg(new BigDecimal("60"));

        SebnStockSnapshot snapshot = new SebnStockSnapshot();
        snapshot.setPartNumber("PN-1");
        snapshot.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot.setCurrentStock(new BigDecimal("20"));
        snapshot.setNominalStock(null); // No nominal stock

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("Test Part");

        when(waoOrderRepository.findAll()).thenReturn(List.of(openOrder));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of(snapshot));
        when(partRepository.findAllById(anyList())).thenReturn(List.of(part));

        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        ProductionNeedDTO need = result.get(0);
        assertThat(need.getImmediateNeed()).isEqualByComparingTo("20");
        assertThat(need.getAdjustedNeed()).isEqualByComparingTo("20"); // Same as immediateNeed
    }

    @Test
    void calculateImmediateNeeds_withStockExceedingBacklog_immediateNeedZero() {
        WaoOrder openOrder = new WaoOrder();
        openOrder.setWaaunr("ORD-1");
        openOrder.setWatenr("PN-1");
        openOrder.setWastat("30");
        openOrder.setWaurmg(new BigDecimal("100"));
        openOrder.setWagfmg(new BigDecimal("60")); // Backlog = 40

        SebnStockSnapshot snapshot = new SebnStockSnapshot();
        snapshot.setPartNumber("PN-1");
        snapshot.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot.setCurrentStock(new BigDecimal("100")); // Stock > backlog
        snapshot.setNominalStock(new BigDecimal("150"));

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("Test Part");

        when(waoOrderRepository.findAll()).thenReturn(List.of(openOrder));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of(snapshot));
        when(partRepository.findAllById(anyList())).thenReturn(List.of(part));

        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        ProductionNeedDTO need = result.get(0);
        assertThat(need.getImmediateNeed()).isEqualByComparingTo("0"); // max(0, 40 - 100)
        assertThat(need.getAdjustedNeed()).isEqualByComparingTo("50"); // max(0, 150 - 100)
    }

    @Test
    void calculateImmediateNeeds_withMultipleOpenOrders_aggregatesBacklog() {
        WaoOrder order1 = new WaoOrder();
        order1.setWaaunr("ORD-1");
        order1.setWatenr("PN-1");
        order1.setWastat("30");
        order1.setWaurmg(new BigDecimal("100"));
        order1.setWagfmg(new BigDecimal("60")); // Backlog = 40

        WaoOrder order2 = new WaoOrder();
        order2.setWaaunr("ORD-2");
        order2.setWatenr("PN-1");
        order2.setWastat("10"); // New
        order2.setWaurmg(new BigDecimal("50"));
        order2.setWagfmg(new BigDecimal("0")); // Backlog = 50

        SebnStockSnapshot snapshot = new SebnStockSnapshot();
        snapshot.setPartNumber("PN-1");
        snapshot.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot.setCurrentStock(new BigDecimal("30"));

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("Test Part");

        when(waoOrderRepository.findAll()).thenReturn(List.of(order1, order2));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of(snapshot));
        when(partRepository.findAllById(anyList())).thenReturn(List.of(part));

        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        ProductionNeedDTO need = result.get(0);
        assertThat(need.getTotalBacklog()).isEqualByComparingTo("90"); // 40 + 50
        assertThat(need.getOpenOrdersCount()).isEqualTo(2);
        assertThat(need.getImmediateNeed()).isEqualByComparingTo("60"); // max(0, 90 - 30)
    }

    @Test
    void calculateImmediateNeeds_withMultipleSnapshots_usesLatestByDate() {
        WaoOrder openOrder = new WaoOrder();
        openOrder.setWaaunr("ORD-1");
        openOrder.setWatenr("PN-1");
        openOrder.setWastat("30");
        openOrder.setWaurmg(new BigDecimal("100"));
        openOrder.setWagfmg(new BigDecimal("60"));

        SebnStockSnapshot oldSnapshot = new SebnStockSnapshot();
        oldSnapshot.setPartNumber("PN-1");
        oldSnapshot.setSnapshotDate(LocalDate.of(2026, 10, 10));
        oldSnapshot.setCurrentStock(new BigDecimal("10"));

        SebnStockSnapshot newSnapshot = new SebnStockSnapshot();
        newSnapshot.setPartNumber("PN-1");
        newSnapshot.setSnapshotDate(LocalDate.of(2026, 10, 12));
        newSnapshot.setCurrentStock(new BigDecimal("25"));

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("Test Part");

        when(waoOrderRepository.findAll()).thenReturn(List.of(openOrder));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of(newSnapshot));
        when(partRepository.findAllById(anyList())).thenReturn(List.of(part));

        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        ProductionNeedDTO need = result.get(0);
        assertThat(need.getCurrentStock()).isEqualByComparingTo("25"); // Latest snapshot
        assertThat(need.getLastSnapshotDate()).isEqualTo(LocalDate.of(2026, 10, 12));
    }

    @Test
    void calculateImmediateNeeds_withZeroQuantities_handlesCorrectly() {
        WaoOrder openOrder = new WaoOrder();
        openOrder.setWaaunr("ORD-1");
        openOrder.setWatenr("PN-1");
        openOrder.setWastat("30");
        openOrder.setWaurmg(new BigDecimal("0"));
        openOrder.setWagfmg(new BigDecimal("0"));

        SebnStockSnapshot snapshot = new SebnStockSnapshot();
        snapshot.setPartNumber("PN-1");
        snapshot.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot.setCurrentStock(new BigDecimal("0"));

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("Test Part");

        when(waoOrderRepository.findAll()).thenReturn(List.of(openOrder));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of(snapshot));
        when(partRepository.findAllById(anyList())).thenReturn(List.of(part));

        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        ProductionNeedDTO need = result.get(0);
        assertThat(need.getTotalBacklog()).isEqualByComparingTo("0");
        assertThat(need.getImmediateNeed()).isEqualByComparingTo("0");
        assertThat(need.getAdjustedNeed()).isEqualByComparingTo("0");
    }

    @Test
    void calculateImmediateNeeds_ordersByAdjustedNeedDescending() {
        // Setup: Multiple parts with different adjusted needs
        WaoOrder order1 = new WaoOrder();
        order1.setWaaunr("ORD-1");
        order1.setWatenr("PN-1");
        order1.setWastat("30");
        order1.setWaurmg(new BigDecimal("100"));
        order1.setWagfmg(new BigDecimal("0"));

        WaoOrder order2 = new WaoOrder();
        order2.setWaaunr("ORD-2");
        order2.setWatenr("PN-2");
        order2.setWastat("30");
        order2.setWaurmg(new BigDecimal("50"));
        order2.setWagfmg(new BigDecimal("0"));

        SebnStockSnapshot snapshot1 = new SebnStockSnapshot();
        snapshot1.setPartNumber("PN-1");
        snapshot1.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot1.setCurrentStock(new BigDecimal("10"));
        snapshot1.setNominalStock(new BigDecimal("50"));

        SebnStockSnapshot snapshot2 = new SebnStockSnapshot();
        snapshot2.setPartNumber("PN-2");
        snapshot2.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot2.setCurrentStock(new BigDecimal("40"));
        snapshot2.setNominalStock(new BigDecimal("50"));

        SebnPart part1 = new SebnPart();
        part1.setPartNumber("PN-1");
        part1.setDescription("Part 1");

        SebnPart part2 = new SebnPart();
        part2.setPartNumber("PN-2");
        part2.setDescription("Part 2");

        when(waoOrderRepository.findAll()).thenReturn(List.of(order1, order2));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of(snapshot1, snapshot2));
        when(partRepository.findAllById(anyList())).thenReturn(List.of(part1, part2));

        // Execute
        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        // Assert: Ordered by adjustedNeed descending
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getPartNumber()).isEqualTo("PN-1"); // adjustedNeed = 90
        assertThat(result.get(1).getPartNumber()).isEqualTo("PN-2"); // adjustedNeed = 10
    }

    @Test
    void calculateImmediateNeeds_withMultipleSnapshotsSameDate_marksAmbiguous() {
        // Setup: Multiple snapshots for the same part on the same date (different warehouses)
        WaoOrder order = new WaoOrder();
        order.setWaaunr("ORD-1");
        order.setWatenr("PN-1");
        order.setWastat("30");
        order.setWaurmg(new BigDecimal("100"));
        order.setWagfmg(new BigDecimal("0"));

        SebnStockSnapshot snapshot1 = new SebnStockSnapshot();
        snapshot1.setPartNumber("PN-1");
        snapshot1.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot1.setCurrentStock(new BigDecimal("10"));
        snapshot1.setNominalStock(new BigDecimal("50"));

        SebnStockSnapshot snapshot2 = new SebnStockSnapshot();
        snapshot2.setPartNumber("PN-1");
        snapshot2.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot2.setCurrentStock(new BigDecimal("20"));
        snapshot2.setNominalStock(new BigDecimal("50"));

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("Part 1");

        when(waoOrderRepository.findAll()).thenReturn(List.of(order));
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of(snapshot1, snapshot2));
        when(partRepository.findAllById(anyList())).thenReturn(List.of(part));

        // Execute
        List<ProductionNeedDTO> result = productionPlanningService.calculateImmediateNeeds();

        // Assert: stockAmbiguous should be true
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getPartNumber()).isEqualTo("PN-1");
        assertThat(result.get(0).getStockAmbiguous()).isTrue();
    }
}
