package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.BacklogAgingDTO;
import com.sebn.dashboard.dto.BacklogAgingDTO.AgingBucket;
import com.sebn.dashboard.dto.BacklogParetoRowDTO;
import com.sebn.dashboard.dto.CriticalOrderDTO;
import com.sebn.dashboard.dto.DashboardFilter;
import com.sebn.dashboard.dto.ProductionSituationDTO;
import com.sebn.dashboard.repository.BacklogRepository;
import com.sebn.dashboard.repository.WaoOrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Production situation, backlog aging and critical-orders services.
 *
 * <p>All aggregations are delegated to MySQL. The reference date is always
 * {@code MAX(WARMDA)} from the dataset — never the server clock.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BacklogInsightsService {

    private static final int MAX_CRITICAL_LIMIT = 10;
    private static final int DEFAULT_CRITICAL_LIMIT = 5;

    private final BacklogRepository backlogRepository;
    private final WaoOrderRepository waoOrderRepository;
    private final ReferenceDateService referenceDateService;

    // ── Production Situation ─────────────────────────────────────────────────

    public ProductionSituationDTO getProductionSituation(DashboardFilter filter) {
        DashboardFilter f = normalize(filter);

        BigDecimal planned  = KpiCalculator.nullToZero(waoOrderRepository.sumPlannedQuantity(f));
        BigDecimal reported = KpiCalculator.nullToZero(waoOrderRepository.sumReportedQuantity(f));
        BigDecimal backlog  = KpiCalculator.backlog(planned, reported);
        BigDecimal rate     = KpiCalculator.completionRate(planned, reported);

        String ref = referenceDateService.getReferenceDate();

        long totalOrders   = backlogRepository.countTotalOrders(f.startDate(), f.endDate(), f.status(), f.partNumber());
        long overdueOrders = ref != null
                ? backlogRepository.countOverdueWithBacklog(ref, f.startDate(), f.endDate(), f.status(), f.partNumber())
                : 0L;

        // Highest-backlog part number: reuse existing aggregate query (top 1)
        String highestBacklogPN = waoOrderRepository
                .findTopPartNumbersByBacklog(f, PageRequest.of(0, 1))
                .stream()
                .filter(p -> p.getBacklog() != null && p.getBacklog().compareTo(BigDecimal.ZERO) > 0)
                .map(p -> p.getPartNumber())
                .findFirst()
                .orElse(null);

        String latestReporting = backlogRepository.findLatestReportingDateInScope(
                f.startDate(), f.endDate(), f.status(), f.partNumber());

        return ProductionSituationDTO.builder()
                .plannedQuantity(planned)
                .reportedQuantity(reported)
                .backlog(backlog)
                .completionRate(rate)
                .totalOrders(totalOrders)
                .overdueOrdersWithBacklog(overdueOrders)
                .highestBacklogPartNumber(highestBacklogPN)
                .latestReportingDate(latestReporting)
                .build();
    }

    // ── Backlog Aging ────────────────────────────────────────────────────────

    public BacklogAgingDTO getBacklogAging(DashboardFilter filter) {
        DashboardFilter f = normalize(filter);
        String ref = referenceDateService.getReferenceDate();

        // When there is no reference date, every order is "unknown due date"
        if (ref == null) {
            long totalWithBacklog = backlogRepository.countTotalWithBacklog(
                    f.startDate(), f.endDate(), f.status(), f.partNumber());
            AgingBucket unknown = extractBucket(
                    backlogRepository.countUnknownDueDate(f.startDate(), f.endDate(), f.status(), f.partNumber()));
            return BacklogAgingDTO.builder()
                    .referenceDate(null)
                    .totalOrdersWithBacklog(totalWithBacklog)
                    .notDue(emptyBucket())
                    .overdue1To3Days(emptyBucket())
                    .overdue4To7Days(emptyBucket())
                    .overdueMoreThan7Days(emptyBucket())
                    .unknownDueDate(unknown)
                    .build();
        }

        long total        = backlogRepository.countTotalWithBacklog(f.startDate(), f.endDate(), f.status(), f.partNumber());
        AgingBucket notDue     = extractBucket(backlogRepository.countNotDue(ref, f.startDate(), f.endDate(), f.status(), f.partNumber()));
        AgingBucket o1to3      = extractBucket(backlogRepository.countOverdue1To3(ref, f.startDate(), f.endDate(), f.status(), f.partNumber()));
        AgingBucket o4to7      = extractBucket(backlogRepository.countOverdue4To7(ref, f.startDate(), f.endDate(), f.status(), f.partNumber()));
        AgingBucket oMore7     = extractBucket(backlogRepository.countOverdueMoreThan7(ref, f.startDate(), f.endDate(), f.status(), f.partNumber()));
        AgingBucket unknown    = extractBucket(backlogRepository.countUnknownDueDate(f.startDate(), f.endDate(), f.status(), f.partNumber()));

        return BacklogAgingDTO.builder()
                .referenceDate(ref)
                .totalOrdersWithBacklog(total)
                .notDue(notDue)
                .overdue1To3Days(o1to3)
                .overdue4To7Days(o4to7)
                .overdueMoreThan7Days(oMore7)
                .unknownDueDate(unknown)
                .build();
    }

    // ── Critical Orders ──────────────────────────────────────────────────────

    public List<CriticalOrderDTO> getCriticalOrders(DashboardFilter filter, Integer limitParam) {
        DashboardFilter f   = normalize(filter);
        String ref          = referenceDateService.getReferenceDate();
        // Use "99991231" as a sentinel when no reference date exists —
        // nothing will be "overdue" relative to a future date.
        String safeRef      = ref != null ? ref : "99991231";
        int limit           = resolveLimit(limitParam);

        return backlogRepository.findCriticalOrders(
                        safeRef, f.startDate(), f.endDate(), f.status(), f.partNumber(), limit)
                .stream()
                .map(row -> mapCriticalOrder(row, safeRef))
                .toList();
    }

    // ── Backlog Pareto ────────────────────────────────────────────────────────

    /**
     * Returns the part-number rows whose cumulative backlog reaches or exceeds
     * 80% of the total positive backlog, capped at 30 rows.
     *
     * <p><strong>Denominator:</strong> the sum of positive part-number backlogs
     * across ALL part numbers in the scope (not just the top 30). This may differ
     * from the global KPI backlog because each PN's negative difference is clamped
     * to zero before summing.
     *
     * <p>Calculation steps:
     * <ol>
     *   <li>Query the global positive backlog sum across all PNs in scope.</li>
     *   <li>Fetch the top 30 PNs by backlog descending (pre-sorted by MySQL).</li>
     *   <li>Compute each PN's individual percentage = backlog / globalSum × 100.</li>
     *   <li>Accumulate a running sum; keep rows until cumulative ≥ 80.</li>
     *   <li>Always include the row that first crosses the threshold.</li>
     * </ol>
     *
     * <p><strong>Important:</strong> The 30-row limit applies only to the displayed
     * rows, not to the denominator. The cumulative percentage may therefore be
     * less than 100% if the remaining PNs contribute to the global backlog.
     */
    public List<BacklogParetoRowDTO> getBacklogPareto(DashboardFilter filter) {
        DashboardFilter f = normalize(filter);

        // Step 1: compute denominator — sum of ALL positive PN backlogs in scope
        BigDecimal denominator = backlogRepository.findGlobalPositiveBacklogSum(
                f.startDate(), f.endDate(), f.status(), f.partNumber());

        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) == 0) {
            return List.of();
        }

        // Step 2: fetch top 30 PNs by backlog (pre-sorted by MySQL)
        List<Object[]> rows = backlogRepository.findBacklogParetoRows(
                f.startDate(), f.endDate(), f.status(), f.partNumber());

        if (rows.isEmpty()) return List.of();

        // Step 3: build Pareto rows with running cumulative percentage
        List<BacklogParetoRowDTO> result = new ArrayList<>();
        BigDecimal cumulative = BigDecimal.ZERO;
        final BigDecimal THRESHOLD = new BigDecimal("80.00");
        final int SCALE = 2;

        for (Object[] row : rows) {
            String pn      = row[0] != null ? row[0].toString().trim() : "";
            BigDecimal pnBacklog = toBigDecimal(row, 1);

            BigDecimal pct = pnBacklog
                    .multiply(BigDecimal.valueOf(100))
                    .divide(denominator, SCALE, RoundingMode.HALF_UP);

            cumulative = cumulative.add(pct).setScale(SCALE, RoundingMode.HALF_UP);

            result.add(BacklogParetoRowDTO.builder()
                    .partNumber(pn)
                    .backlog(pnBacklog)
                    .percentage(pct)
                    .cumulativePercentage(cumulative)
                    .build());

            // Stop as soon as the 80% threshold is reached or exceeded
            if (cumulative.compareTo(THRESHOLD) >= 0) break;
        }

        return result;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private static DashboardFilter normalize(DashboardFilter filter) {
        return filter != null ? filter : DashboardFilter.empty();
    }

    /** Extracts (count, backlogQuantity) from a List<Object[]> returned by a COUNT/SUM native query. */
    static AgingBucket extractBucket(List<Object[]> rows) {
        if (rows == null || rows.isEmpty()) return emptyBucket();
        Object[] row = rows.get(0);
        if (row == null || row.length < 2) return emptyBucket();
        long count   = row[0] instanceof Number n ? n.longValue() : 0L;
        BigDecimal q = row[1] instanceof BigDecimal bd ? bd
                     : row[1] instanceof Number n2     ? BigDecimal.valueOf(n2.doubleValue())
                     : BigDecimal.ZERO;
        return AgingBucket.builder().orderCount(count).backlogQuantity(q).build();
    }

    static AgingBucket emptyBucket() {
        return AgingBucket.builder().orderCount(0).backlogQuantity(BigDecimal.ZERO).build();
    }

    private static int resolveLimit(Integer requested) {
        if (requested == null || requested <= 0) return DEFAULT_CRITICAL_LIMIT;
        return Math.min(requested, MAX_CRITICAL_LIMIT);
    }

    private static CriticalOrderDTO mapCriticalOrder(Object[] row, String referenceDate) {
        // Columns from the native query (see BacklogRepository.findCriticalOrders):
        // 0:orderNumber 1:partNumber 2:plannedEndDate 3:plannedQty 4:reportedQty
        // 5:backlog 6:completionRate 7:status 8:daysOverdue 9:overdue(0/1)
        String orderNumber   = str(row, 0);
        String partNumber    = str(row, 1);
        String plannedEndDate = str(row, 2);
        BigDecimal planned   = bd(row, 3);
        BigDecimal reported  = bd(row, 4);
        BigDecimal backlog   = bd(row, 5);
        BigDecimal rate      = bd(row, 6);
        String status        = str(row, 7);
        int daysOverdue      = row[8] instanceof Number n ? n.intValue() : 0;
        boolean overdue      = row[9] instanceof Number n && n.intValue() == 1;

        return CriticalOrderDTO.builder()
                .orderNumber(orderNumber)
                .partNumber(partNumber)
                .plannedEndDate(isValidYyyymmdd(plannedEndDate) ? plannedEndDate : null)
                .plannedQuantity(planned)
                .reportedQuantity(reported)
                .backlog(backlog)
                .completionRate(rate)
                .status(status)
                .daysOverdue(daysOverdue)
                .overdue(overdue)
                .build();
    }

    private static String str(Object[] row, int idx) {
        if (idx >= row.length || row[idx] == null) return null;
        String s = row[idx].toString().trim();
        return s.isEmpty() ? null : s;
    }

    private static BigDecimal bd(Object[] row, int idx) {
        if (idx >= row.length || row[idx] == null) return BigDecimal.ZERO;
        if (row[idx] instanceof BigDecimal bd) return bd;
        if (row[idx] instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        return BigDecimal.ZERO;
    }

    private static BigDecimal toBigDecimal(Object[] row, int idx) {
        return bd(row, idx);
    }

    static boolean isValidYyyymmdd(String s) {
        return s != null && s.matches("^\\d{8}$");
    }
}
