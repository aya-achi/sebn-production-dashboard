package com.sebn.dashboard.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression tests documenting the three intentionally distinct backlog
 * definitions used across the application.
 *
 * <h3>Backlog definitions</h3>
 * <ol>
 *   <li><strong>Dashboard KPI backlog</strong> — {@code MAX(0, SUM(WAURMG) – SUM(WAGFMG))}
 *       across <em>all</em> statuses. Represents the overall production shortfall
 *       regardless of order lifecycle state.
 *       Formula: {@link KpiCalculator#backlog(BigDecimal, BigDecimal)}</li>
 *   <li><strong>Advisor / Risk backlog</strong> — same formula per order, but applied
 *       <em>only to non-completed orders</em> (WASTAT ≠ 50). Represents actionable
 *       production backlog where intervention is still possible.
 *       Used in: {@code ProductionAdvisorService}, {@code RiskAnalysisService},
 *       {@code WaoOrderRepository.getBacklog()}.</li>
 *   <li><strong>Pareto backlog</strong> — {@code MAX(0, SUM(WAURMG) – SUM(WAGFMG))} per
 *       part number, excluding status=50 orders. Groups by PN to find
 *       Pareto contributors.
 *       Used in: {@code BacklogRepository.findBacklogParetoRows()}.</li>
 * </ol>
 *
 * <p>The Dashboard KPI total (e.g. 1,636,354) will always be &ge; the Advisor total
 * (e.g. 465,060) because completed orders may still carry a planned–reported gap
 * that contributes to the KPI but is excluded from the Advisor.
 */
class BacklogDefinitionTest {

    // ── KPI formula (KpiCalculator.backlog) ──────────────────────────────────

    @Test
    void kpiBacklog_plannedExceedsReported_returnsPositiveDifference() {
        BigDecimal result = KpiCalculator.backlog(new BigDecimal("1000"), new BigDecimal("400"));
        assertThat(result).isEqualByComparingTo("600");
    }

    @Test
    void kpiBacklog_reportedExceedsPlanned_floorsAtZero() {
        // Reported > Planned should never produce negative backlog
        BigDecimal result = KpiCalculator.backlog(new BigDecimal("400"), new BigDecimal("600"));
        assertThat(result).isEqualByComparingTo("0");
    }

    @Test
    void kpiBacklog_equalValues_returnsZero() {
        BigDecimal result = KpiCalculator.backlog(new BigDecimal("500"), new BigDecimal("500"));
        assertThat(result).isEqualByComparingTo("0");
    }

    @Test
    void kpiBacklog_nullPlanned_treatedAsZero() {
        BigDecimal result = KpiCalculator.backlog(null, new BigDecimal("100"));
        // 0 - 100 = -100, floored to 0
        assertThat(result).isEqualByComparingTo("0");
    }

    @Test
    void kpiBacklog_nullReported_treatedAsZero() {
        BigDecimal result = KpiCalculator.backlog(new BigDecimal("500"), null);
        assertThat(result).isEqualByComparingTo("500");
    }

    @Test
    void kpiBacklog_bothNull_returnsZero() {
        assertThat(KpiCalculator.backlog(null, null)).isEqualByComparingTo("0");
    }

    @Test
    void kpiBacklog_zeroPlanAndZeroReported_returnsZero() {
        assertThat(KpiCalculator.backlog(BigDecimal.ZERO, BigDecimal.ZERO)).isEqualByComparingTo("0");
    }

    // ── Advisor formula: excludes status=50 ──────────────────────────────────

    /**
     * Verifies the business rule: the Advisor backlog sum always equals or is less
     * than the Dashboard KPI backlog, because status=50 orders that still carry
     * a planned–reported gap are excluded from the Advisor but included in the KPI.
     */
    @Test
    void advisorBacklog_alwaysLeOrEqualToDashboardKpi() {
        // Simulate: 3 orders
        //   Order 1 (status=50, completed): planned=400, reported=300 → gap=100 (excluded from Advisor)
        //   Order 2 (status=30, open):      planned=600, reported=200 → gap=400 (included)
        //   Order 3 (status=15, transferred):planned=200, reported=100 → gap=100 (included)

        // KPI counts all: 400+600+200 - 300+200+100 = 1200 - 600 = 600
        BigDecimal kpiPlanned  = new BigDecimal("1200");
        BigDecimal kpiReported = new BigDecimal("600");
        BigDecimal kpiBacklog  = KpiCalculator.backlog(kpiPlanned, kpiReported);

        // Advisor counts only non-50: 600+200 - 200+100 = 800 - 300 = 500
        BigDecimal advisorBacklog = BigDecimal.ZERO
            .add(KpiCalculator.backlog(new BigDecimal("600"), new BigDecimal("200")))
            .add(KpiCalculator.backlog(new BigDecimal("200"), new BigDecimal("100")));

        assertThat(kpiBacklog).isEqualByComparingTo("600");
        assertThat(advisorBacklog).isEqualByComparingTo("500");
        assertThat(advisorBacklog).isLessThanOrEqualTo(kpiBacklog);
    }

    /**
     * Verifies that when no completed orders have gaps, KPI and Advisor backlogs
     * agree — the difference is zero when all orders are open.
     */
    @Test
    void advisorBacklog_equalsKpi_whenNoCompletedOrdersHaveGaps() {
        // All orders are open (status ≠ 50) with gaps
        BigDecimal kpiPlanned  = new BigDecimal("900");
        BigDecimal kpiReported = new BigDecimal("400");
        BigDecimal kpiBacklog  = KpiCalculator.backlog(kpiPlanned, kpiReported);

        BigDecimal advisorBacklog = BigDecimal.ZERO
            .add(KpiCalculator.backlog(new BigDecimal("500"), new BigDecimal("200")))
            .add(KpiCalculator.backlog(new BigDecimal("400"), new BigDecimal("200")));

        // Both should equal 500
        assertThat(kpiBacklog).isEqualByComparingTo("500");
        assertThat(advisorBacklog).isEqualByComparingTo("500");
    }

    // ── Per-order floor at zero ───────────────────────────────────────────────

    @Test
    void perOrderBacklog_negativeGapFlooredAtZero_notSubtractedFromOtherOrders() {
        // Order A: reported > planned (over-delivery) → contributes 0 to backlog, not -50
        BigDecimal orderA = KpiCalculator.backlog(new BigDecimal("100"), new BigDecimal("150"));
        // Order B: normal backlog
        BigDecimal orderB = KpiCalculator.backlog(new BigDecimal("300"), new BigDecimal("100"));

        BigDecimal total = orderA.add(orderB);
        // Should be 0 + 200 = 200, not 150 (over-delivery not carried forward)
        assertThat(orderA).isEqualByComparingTo("0");
        assertThat(total).isEqualByComparingTo("200");
    }

    // ── neverNegative helper ─────────────────────────────────────────────────

    @Test
    void neverNegative_negativeSqlAggregate_floorsAtZero() {
        // SQL SUM(WAURMG - WAGFMG) can return negative when reported > planned in aggregate
        BigDecimal sqlAggregate = new BigDecimal("-50");
        assertThat(KpiCalculator.neverNegative(sqlAggregate)).isEqualByComparingTo("0");
    }

    @Test
    void neverNegative_positiveValue_unchanged() {
        assertThat(KpiCalculator.neverNegative(new BigDecimal("300"))).isEqualByComparingTo("300");
    }

    @Test
    void neverNegative_null_returnsZero() {
        assertThat(KpiCalculator.neverNegative(null)).isEqualByComparingTo("0");
    }
}
