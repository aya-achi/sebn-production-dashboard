package com.sebn.dashboard.controller;

import com.sebn.dashboard.dto.BacklogAgingDTO;
import com.sebn.dashboard.dto.BacklogParetoRowDTO;
import com.sebn.dashboard.dto.BacklogTrendDTO;
import com.sebn.dashboard.dto.CriticalOrderDTO;
import com.sebn.dashboard.dto.DashboardFilter;
import com.sebn.dashboard.dto.DashboardKpiDTO;
import com.sebn.dashboard.dto.DataFreshnessDTO;
import com.sebn.dashboard.dto.PartBacklogDTO;
import com.sebn.dashboard.dto.ProductionSituationDTO;
import com.sebn.dashboard.dto.ProductionTrendDTO;
import com.sebn.dashboard.dto.StatusDTO;
import com.sebn.dashboard.service.BacklogInsightsService;
import com.sebn.dashboard.service.DashboardFilterFactory;
import com.sebn.dashboard.service.DashboardService;
import com.sebn.dashboard.service.DataFreshnessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@Validated
@Tag(name = "Dashboard", description = "Production dashboard KPIs, trends and aggregations")
public class DashboardController {

    private final DashboardService dashboardService;
    private final DataFreshnessService dataFreshnessService;
    private final BacklogInsightsService backlogInsightsService;

    @GetMapping("/kpis")
    @Operation(summary = "Dashboard KPIs")
    public ResponseEntity<DashboardKpiDTO> getKpis(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {

        return ResponseEntity.ok(dashboardService.getDashboardKPIs(toFilter(startDate, endDate, status, partNumber, fromTime, toTime)));
    }

    @GetMapping("/status")
    public ResponseEntity<List<StatusDTO>> getOrdersByStatus(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {

        return ResponseEntity.ok(dashboardService.getOrdersByStatus(toFilter(startDate, endDate, status, partNumber, fromTime, toTime)));
    }

    @GetMapping("/top-backlog")
    public ResponseEntity<List<PartBacklogDTO>> getTopBacklogParts(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {

        return ResponseEntity.ok(
                dashboardService.getTop10BacklogParts(toFilter(startDate, endDate, status, partNumber, fromTime, toTime)));
    }

    @GetMapping("/backlog")
    public ResponseEntity<Map<String, BigDecimal>> getBacklog(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {

        return ResponseEntity.ok(
                Map.of("backlog", dashboardService.getBacklog(toFilter(startDate, endDate, status, partNumber, fromTime, toTime))));
    }

    @GetMapping("/completion-rate")
    public ResponseEntity<Map<String, BigDecimal>> getCompletionRate(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {

        return ResponseEntity.ok(Map.of(
                "completionRate",
                dashboardService.getCompletionRate(toFilter(startDate, endDate, status, partNumber, fromTime, toTime))));
    }

    @GetMapping("/production-trend")
    @Operation(
            summary = "Planned vs reported over time",
            description = "Daily planned (SUM WAURMG) and reported (SUM WAGFMG) grouped by WAENTE")
    public ResponseEntity<List<ProductionTrendDTO>> getProductionTrend(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {

        return ResponseEntity.ok(
                dashboardService.getProductionTrend(toFilter(startDate, endDate, status, partNumber, fromTime, toTime)));
    }

    @GetMapping("/backlog-trend")
    @Operation(
            summary = "Cumulative backlog trend",
            description = "Running backlog within the selected period, floored at zero")
    public ResponseEntity<List<BacklogTrendDTO>> getBacklogTrend(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {

        return ResponseEntity.ok(
                dashboardService.getBacklogTrend(toFilter(startDate, endDate, status, partNumber, fromTime, toTime)));
    }

    @GetMapping("/data-freshness")
    @Operation(
            summary = "Dataset freshness metadata",
            description = "Returns the latest reporting timestamp (WARMDA+WARMUZ) and " +
                          "order modification date (WAAEDA) from the database, plus the " +
                          "configured data mode. All values are derived from MySQL — the " +
                          "server clock is never used as a data timestamp.")
    public ResponseEntity<DataFreshnessDTO> getDataFreshness() {
        return ResponseEntity.ok(dataFreshnessService.getDataFreshness());
    }

    @GetMapping("/production-situation")
    @Operation(
            summary = "Production situation summary",
            description = "Compact summary of the currently selected scope: " +
                          "remaining backlog, completion rate, total orders, overdue count, " +
                          "highest-backlog part and latest reporting date. " +
                          "All values are derived from the database.")
    public ResponseEntity<ProductionSituationDTO> getProductionSituation(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {
        return ResponseEntity.ok(
                backlogInsightsService.getProductionSituation(toFilter(startDate, endDate, status, partNumber, fromTime, toTime)));
    }

    @GetMapping("/backlog-aging")
    @Operation(
            summary = "Backlog aging by planned end-date delay",
            description = "Groups open production backlog (WAURMG - WAGFMG > 0) into " +
                          "aging buckets based on how many days WASTTE is before the " +
                          "reference date (MAX WARMDA from the dataset, not the server clock). " +
                          "Buckets: notDue, 1-3 days, 4-7 days, >7 days, unknown due date.")
    public ResponseEntity<BacklogAgingDTO> getBacklogAging(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {
        return ResponseEntity.ok(
                backlogInsightsService.getBacklogAging(toFilter(startDate, endDate, status, partNumber, fromTime, toTime)));
    }

    @GetMapping("/critical-orders")
    @Operation(
            summary = "Critical orders with remaining backlog",
            description = "Returns orders with backlog > 0, sorted by overdue status, " +
                          "days overdue descending, backlog descending, order number ascending. " +
                          "limit defaults to 5, maximum 10.")
    public ResponseEntity<List<CriticalOrderDTO>> getCriticalOrders(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime,
            @RequestParam(required = false) Integer limit) {
        return ResponseEntity.ok(
                backlogInsightsService.getCriticalOrders(
                        toFilter(startDate, endDate, status, partNumber, fromTime, toTime), limit));
    }

    @GetMapping("/backlog-pareto")
    @Operation(
            summary = "Backlog Pareto by Part Number",
            description = "Returns the part-number rows whose cumulative backlog " +
                          "reaches or exceeds 80% of the total positive backlog " +
                          "(capped at 30 rows, sorted by backlog descending). " +
                          "The Pareto denominator is the sum of positive backlog " +
                          "calculated independently by Part Number. This total may " +
                          "differ from the global backlog KPI because negative PN " +
                          "differences are clamped independently.")
    public ResponseEntity<List<BacklogParetoRowDTO>> getBacklogPareto(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String fromTime,
            @RequestParam(required = false) String toTime) {
        return ResponseEntity.ok(
                backlogInsightsService.getBacklogPareto(
                        toFilter(startDate, endDate, status, partNumber, fromTime, toTime)));
    }

    private DashboardFilter toFilter(
            String startDate,
            String endDate,
            String status,
            String partNumber,
            String fromTime,
            String toTime) {
        return DashboardFilterFactory.from(startDate, endDate, status, partNumber, fromTime, toTime);
    }
}
