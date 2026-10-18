package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.BacklogParetoRowDTO;
import com.sebn.dashboard.dto.DashboardFilter;
import com.sebn.dashboard.repository.BacklogRepository;
import com.sebn.dashboard.repository.WaoOrderRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Pageable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link BacklogInsightsService#getBacklogPareto(DashboardFilter)}.
 *
 * Pareto rules under test:
 *  - Group by part number; each backlog = MAX(0, SUM(WAURMG) − SUM(WAGFMG))
 *  - Exclude completed orders (status 50)
 *  - Sort by backlog descending, part number ascending as tie-breaker
 *  - Exclude zero-backlog part numbers
 *  - Individual percentage = backlog / GLOBAL sum of positive backlogs × 100 (2 dp)
 *  - The denominator includes ALL part numbers in scope, not just the top 30
 *  - Cumulative percentage accumulates in sort order
 *  - Stop when cumulative >= 80 (always include the crossing row)
 *  - Cap at 30 rows maximum (display limit only, not denominator limit)
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BacklogParetoServiceTest {

    @Mock BacklogRepository backlogRepository;
    @Mock WaoOrderRepository waoOrderRepository;
    @Mock ReferenceDateService referenceDateService;

    @InjectMocks BacklogInsightsService service;

    @BeforeEach
    void stubDefaults() {
        when(referenceDateService.getReferenceDate()).thenReturn("20260804");
        when(waoOrderRepository.sumPlannedQuantity(any())).thenReturn(BigDecimal.ZERO);
        when(waoOrderRepository.sumReportedQuantity(any())).thenReturn(BigDecimal.ZERO);
        when(waoOrderRepository.sumScrappedQuantity(any())).thenReturn(BigDecimal.ZERO);
        when(waoOrderRepository.findTopPartNumbersByBacklog(any(), any(Pageable.class))).thenReturn(List.of());
        when(backlogRepository.countTotalOrders(any(), any(), any(), any())).thenReturn(0L);
        when(backlogRepository.countOverdueWithBacklog(any(), any(), any(), any(), any())).thenReturn(0L);
        when(backlogRepository.findLatestReportingDateInScope(any(), any(), any(), any())).thenReturn(null);
        when(backlogRepository.countTotalWithBacklog(any(), any(), any(), any())).thenReturn(0L);
        when(backlogRepository.countNotDue(any(), any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.countOverdue1To3(any(), any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.countOverdue4To7(any(), any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.countOverdueMoreThan7(any(), any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.countUnknownDueDate(any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.findCriticalOrders(any(), any(), any(), any(), any(), anyInt())).thenReturn(List.of());
        // Default Pareto: empty
        when(backlogRepository.findGlobalPositiveBacklogSum(any(), any(), any(), any())).thenReturn(BigDecimal.ZERO);
        when(backlogRepository.findBacklogParetoRows(any(), any(), any(), any())).thenReturn(List.of());
    }

    // ── Empty and no-positive-backlog ────────────────────────────────────────

    @Test
    void emptyRepository_returnsEmptyList() {
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(BigDecimal.ZERO);
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(List.of());

        assertThat(service.getBacklogPareto(DashboardFilter.empty())).isEmpty();
    }

    @Test
    void zeroDenominator_returnsEmptyList() {
        // Global sum is 0 → must not divide → return empty
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(BigDecimal.ZERO);
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("PN_A", bd(0))));

        assertThat(service.getBacklogPareto(DashboardFilter.empty())).isEmpty();
    }

    // ── Single part number ───────────────────────────────────────────────────

    @Test
    void singlePartNumber_cumulative100Percent() {
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(1000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("WHT001", bd(1000))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());

        assertThat(result).hasSize(1);
        BacklogParetoRowDTO r = result.get(0);
        assertThat(r.getPartNumber()).isEqualTo("WHT001");
        assertThat(r.getBacklog()).isEqualByComparingTo("1000");
        assertThat(r.getPercentage()).isEqualByComparingTo("100.00");
        assertThat(r.getCumulativePercentage()).isEqualByComparingTo("100.00");
    }

    // ── Grouping and descending order ────────────────────────────────────────

    @Test
    void twoPartsEqualBacklog_stableAlphabeticTieTieBreak() {
        // The SQL sorts by backlog DESC, WATENR ASC — the service receives them already sorted
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(1000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("PN_A", bd(500)), row("PN_B", bd(500))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());
        // PN_A before PN_B (already sorted by SQL; service preserves order)
        assertThat(result.get(0).getPartNumber()).isEqualTo("PN_A");
        assertThat(result.get(1).getPartNumber()).isEqualTo("PN_B");
    }

    @Test
    void descendingBacklogOrder_largestFirst() {
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(1600));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("BIG", bd(900)), row("MED", bd(600)), row("SML", bd(100))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());
        // All rows reach cumulative ~56%, ~95%, ~100% — all three are returned (cumulative <80 after 2nd)
        assertThat(result.get(0).getPartNumber()).isEqualTo("BIG");
    }

    // ── Individual percentage ────────────────────────────────────────────────

    @Test
    void individualPercentage_calculatedCorrectly() {
        // 500 / 2000 = 25%, 1500 / 2000 = 75%
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(2000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("LARGE", bd(1500)), row("SMALL", bd(500))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());

        assertThat(result.get(0).getPercentage()).isEqualByComparingTo("75.00");
        assertThat(result.get(1).getPercentage()).isEqualByComparingTo("25.00");
    }

    // ── Cumulative percentage ────────────────────────────────────────────────

    @Test
    void cumulativePercentage_accumulates() {
        // 1000 + 500 + 500 = 2000 total
        // PN1 = 50%, PN2 = 25% (cum=75%), PN3 = 25% (cum=100%)
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(2000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("PN1", bd(1000)), row("PN2", bd(500)), row("PN3", bd(500))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());

        assertThat(result.get(0).getCumulativePercentage()).isEqualByComparingTo("50.00");
        assertThat(result.get(1).getCumulativePercentage()).isEqualByComparingTo("75.00");
        assertThat(result.get(2).getCumulativePercentage()).isEqualByComparingTo("100.00");
    }

    // ── 80% threshold ────────────────────────────────────────────────────────

    @Test
    void rowCrossing80_isIncluded() {
        // PN1=60%, PN2=20% (cumulative=80% exactly) → both returned
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(1000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("PN1", bd(600)), row("PN2", bd(200)), row("PN3", bd(200))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());

        // PN1 cumulative=60%; PN2 cumulative=80% → stop here (threshold reached)
        assertThat(result).hasSize(2);
        assertThat(result.get(1).getCumulativePercentage()).isEqualByComparingTo("80.00");
    }

    @Test
    void rowCrossing80_exactBoundary_includesThresholdRow() {
        // Two equal parts at 50% each: first row = 50% (not enough), second = 100% → both
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(2000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("PN1", bd(1000)), row("PN2", bd(1000))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());
        // cumulative after PN1 = 50 < 80 → continue; after PN2 = 100 ≥ 80 → stop
        assertThat(result).hasSize(2);
    }

    @Test
    void firstRowAlreadyExceeds80_onlyOneRowReturned() {
        // One dominant PN at 90% of total; rest is one small PN
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(10000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("DOMINANT", bd(9000)), row("MINOR", bd(1000))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());
        // DOMINANT = 90% ≥ 80 → stop after first row
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getPartNumber()).isEqualTo("DOMINANT");
        assertThat(result.get(0).getCumulativePercentage()).isEqualByComparingTo("90.00");
    }

    // ── 30-row cap ───────────────────────────────────────────────────────────

    @Test
    void maximumCap_30Rows_respectedByRepository() {
        // The 30-row cap is enforced by the LIMIT 30 in the SQL query.
        // The service receives at most 30 rows; if all are needed to reach 80%
        // it returns all 30.
        List<Object[]> manyRows = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            manyRows.add(row("PN_" + String.format("%02d", i), bd(100)));
        }
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(3000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(manyRows);

        // 30 rows × 3.33% each → cumulative passes 80% at row 25 (25 × 3.33 ≈ 83%)
        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());
        assertThat(result.size()).isLessThanOrEqualTo(30);
        assertThat(result.get(result.size() - 1).getCumulativePercentage().compareTo(new BigDecimal("80"))).isGreaterThanOrEqualTo(0);
    }

    // ── Global denominator vs top-30 subset ─────────────────────────────────────

    @Test
    void percentagesUseGlobalDenominator_notTop30Subset() {
        // Global sum = 10,000 (100 PNs)
        // Top 30 subset sum = 3,000
        // First PN in top 30 = 500 → should be 5% of global, not 16.67% of subset
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(10000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("PN_001", bd(500)), row("PN_002", bd(400))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());

        // 500 / 10000 = 5%, 400 / 10000 = 4%
        assertThat(result.get(0).getPercentage()).isEqualByComparingTo("5.00");
        assertThat(result.get(1).getPercentage()).isEqualByComparingTo("4.00");
        // Cumulative = 9%, not 100%
        assertThat(result.get(1).getCumulativePercentage()).isEqualByComparingTo("9.00");
    }

    @Test
    void cumulativeLessThan100Percent_whenRemainingPnsContribute() {
        // Global sum = 50,000 (many PNs)
        // Top 30 displayed sum = 10,000
        // Cumulative should be 20% of global, not forced to 100%
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(50000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("PN_001", bd(5000)), row("PN_002", bd(3000)), row("PN_003", bd(2000))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(DashboardFilter.empty());

        // 5000/50000=10%, 3000/50000=6%, 2000/50000=4%
        assertThat(result.get(0).getPercentage()).isEqualByComparingTo("10.00");
        assertThat(result.get(1).getPercentage()).isEqualByComparingTo("6.00");
        assertThat(result.get(2).getPercentage()).isEqualByComparingTo("4.00");
        // Cumulative = 20%, which is < 80% so all 3 rows returned
        assertThat(result).hasSize(3);
        assertThat(result.get(2).getCumulativePercentage()).isEqualByComparingTo("20.00");
    }

    // ── Filter propagation ───────────────────────────────────────────────────

    @Test
    void filtersPropagated_toRepository() {
        DashboardFilter filter = new DashboardFilter("20260701", "20260731", "50", "WHT003013", null, null);
        when(backlogRepository.findGlobalPositiveBacklogSum("20260701", "20260731", "50", "WHT003013"))
                .thenReturn(bd(5000));
        when(backlogRepository.findBacklogParetoRows("20260701", "20260731", "50", "WHT003013"))
                .thenReturn(rows(row("WHT003013", bd(5000))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(filter);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getPartNumber()).isEqualTo("WHT003013");
    }

    @Test
    void nullFilter_treatedAsEmpty() {
        when(backlogRepository.findGlobalPositiveBacklogSum(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(bd(1000));
        when(backlogRepository.findBacklogParetoRows(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(rows(row("PN_A", bd(1000))));

        List<BacklogParetoRowDTO> result = service.getBacklogPareto(null);
        assertThat(result).hasSize(1);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private static BigDecimal bd(double v) { return BigDecimal.valueOf(v); }

    private static Object[] row(String pn, BigDecimal backlog) {
        return new Object[]{pn, backlog};
    }

    private static List<Object[]> rows(Object[]... entries) {
        List<Object[]> list = new ArrayList<>();
        for (Object[] e : entries) list.add(e);
        return list;
    }

    private static List<Object[]> emptyRow() {
        List<Object[]> list = new ArrayList<>();
        list.add(new Object[]{0L, BigDecimal.ZERO});
        return list;
    }
}
