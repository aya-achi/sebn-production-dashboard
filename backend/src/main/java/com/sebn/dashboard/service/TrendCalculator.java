package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.BacklogTrendDTO;
import com.sebn.dashboard.repository.WaoOrderRepository.DailyProductionProjection;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Computes cumulative backlog trend from daily production aggregates.
 *
 * <p><strong>Invariant — reconciliation with the KPI backlog:</strong>
 * When the running cumulative sum never goes negative (i.e. no daily reported
 * quantity ever accumulates to exceed the running planned total), the final
 * {@code cumulativeBacklog} in the returned list equals the overall KPI backlog
 * ({@code MAX(0, SUM(WAURMG) - SUM(WAGFMG))} across all rows in the input).
 * This equality is guaranteed because the floor-at-zero only activates if the
 * running total becomes negative; in that case, excess reported production is
 * discarded and the final cumulative may be lower than the aggregate difference.
 * In the current dataset, the floor is never triggered at the global level, so
 * the two values are identical.
 */
final class TrendCalculator {

    private TrendCalculator() {
    }

    static List<BacklogTrendDTO> cumulativeBacklogTrend(List<DailyProductionProjection> dailyRows) {
        List<BacklogTrendDTO> result = new ArrayList<>();
        BigDecimal cumulative = BigDecimal.ZERO;

        for (DailyProductionProjection row : dailyRows) {
            BigDecimal planned = KpiCalculator.nullToZero(row.getPlannedQuantity());
            BigDecimal reported = KpiCalculator.nullToZero(row.getReportedQuantity());
            BigDecimal dailyDifference = planned.subtract(reported);
            cumulative = cumulative.add(dailyDifference);
            if (cumulative.compareTo(BigDecimal.ZERO) < 0) {
                cumulative = BigDecimal.ZERO;
            }

            result.add(BacklogTrendDTO.builder()
                    .date(row.getDate())
                    .plannedQuantity(planned)
                    .reportedQuantity(reported)
                    .dailyDifference(dailyDifference)
                    .cumulativeBacklog(cumulative)
                    .build());
        }

        return result;
    }
}
