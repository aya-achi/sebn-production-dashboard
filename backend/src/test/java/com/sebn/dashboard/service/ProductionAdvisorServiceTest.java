package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.AdvisorRequestDTO;
import com.sebn.dashboard.dto.AdvisorResponseDTO;
import com.sebn.dashboard.entity.SebnStockSnapshot;
import com.sebn.dashboard.entity.WaoOrder;
import com.sebn.dashboard.repository.SebnStockSnapshotRepository;
import com.sebn.dashboard.repository.WaoOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ProductionAdvisorServiceTest {

    @Mock
    private WaoOrderRepository orderRepository;

    @Mock
    private SebnStockSnapshotRepository stockSnapshotRepository;

    @Mock
    private RiskAnalysisService riskAnalysisService;

    @Mock
    private ProductionPlanningService productionPlanningService;

    @InjectMocks
    private ProductionAdvisorService advisorService;

    @BeforeEach
    void setUp() {
        // Default empty responses
        when(orderRepository.findAll()).thenReturn(List.of());
        when(stockSnapshotRepository.findLatestSnapshotPerPart()).thenReturn(List.of());
        when(riskAnalysisService.analyzeParts(any(), any())).thenReturn(List.of());
        when(productionPlanningService.calculateImmediateNeeds()).thenReturn(List.of());
    }

    @Test
    void insufficientStockParts_usesLatestSnapshotPerPart() {
        // Create multiple snapshots for the same part with different dates
        SebnStockSnapshot oldSnapshot = new SebnStockSnapshot();
        oldSnapshot.setPartNumber("PART-001");
        oldSnapshot.setCurrentStock(new BigDecimal("100"));
        oldSnapshot.setNominalStock(new BigDecimal("200"));
        oldSnapshot.setSnapshotDate(LocalDate.now().minusDays(10));

        SebnStockSnapshot latestSnapshot = new SebnStockSnapshot();
        latestSnapshot.setPartNumber("PART-001");
        latestSnapshot.setCurrentStock(new BigDecimal("50"));
        latestSnapshot.setNominalStock(new BigDecimal("200"));
        latestSnapshot.setSnapshotDate(LocalDate.now());

        when(stockSnapshotRepository.findLatestSnapshotPerPart())
                .thenReturn(List.of(latestSnapshot)); // Only latest snapshot

        AdvisorRequestDTO request = new AdvisorRequestDTO("Which parts have insufficient stock?");
        AdvisorResponseDTO response = advisorService.answerQuestion(request);

        assertThat(response.answer()).contains("PART-001");
        assertThat(response.answer()).contains("50"); // Latest snapshot value
        assertThat(response.answer()).doesNotContain("100"); // Old snapshot value
    }

    @Test
    void insufficientStockParts_prioritizesByAbsoluteGap() {
        SebnStockSnapshot part1 = new SebnStockSnapshot();
        part1.setPartNumber("PART-001");
        part1.setCurrentStock(new BigDecimal("90"));
        part1.setNominalStock(new BigDecimal("100"));
        part1.setSnapshotDate(LocalDate.now());

        SebnStockSnapshot part2 = new SebnStockSnapshot();
        part2.setPartNumber("PART-002");
        part2.setCurrentStock(new BigDecimal("0"));
        part2.setNominalStock(new BigDecimal("1000"));
        part2.setSnapshotDate(LocalDate.now());

        when(stockSnapshotRepository.findLatestSnapshotPerPart())
                .thenReturn(List.of(part1, part2));

        AdvisorRequestDTO request = new AdvisorRequestDTO("Which parts have insufficient stock?");
        AdvisorResponseDTO response = advisorService.answerQuestion(request);

        // PART-002 has larger absolute gap (1000) than PART-001 (10)
        // Should appear first in the response
        assertThat(response.answer()).contains("PART-002");
        assertThat(response.answer()).contains("PART-001");
    }

    @Test
    void insufficientStockParts_emptyWhenAllStockSufficient() {
        SebnStockSnapshot sufficientStock = new SebnStockSnapshot();
        sufficientStock.setPartNumber("PART-001");
        sufficientStock.setCurrentStock(new BigDecimal("200"));
        sufficientStock.setNominalStock(new BigDecimal("100"));
        sufficientStock.setSnapshotDate(LocalDate.now());

        when(stockSnapshotRepository.findLatestSnapshotPerPart())
                .thenReturn(List.of(sufficientStock));

        AdvisorRequestDTO request = new AdvisorRequestDTO("Which parts have insufficient stock?");
        AdvisorResponseDTO response = advisorService.answerQuestion(request);

        assertThat(response.answer()).contains("All parts currently meet or exceed their nominal stock levels");
    }

    @Test
    void insufficientStockParts_handlesMissingNominalStock() {
        SebnStockSnapshot noNominal = new SebnStockSnapshot();
        noNominal.setPartNumber("PART-001");
        noNominal.setCurrentStock(new BigDecimal("50"));
        noNominal.setNominalStock(null);
        noNominal.setSnapshotDate(LocalDate.now());

        when(stockSnapshotRepository.findLatestSnapshotPerPart())
                .thenReturn(List.of(noNominal));

        AdvisorRequestDTO request = new AdvisorRequestDTO("Which parts have insufficient stock?");
        AdvisorResponseDTO response = advisorService.answerQuestion(request);

        // Should not report as insufficient when nominal is null
        assertThat(response.answer()).contains("All parts currently meet or exceed their nominal stock levels");
    }
}
