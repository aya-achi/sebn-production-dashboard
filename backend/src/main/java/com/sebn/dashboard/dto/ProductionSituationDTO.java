package com.sebn.dashboard.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Builder;
import lombok.Value;

/**
 * Summary of the production situation for the currently selected scope.
 * All values are derived from real database aggregations — no invented data.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Production situation summary for the selected filters")
public class ProductionSituationDTO {

    @Schema(description = "Planned quantity in scope (SUM WAURMG)")
    BigDecimal plannedQuantity;

    @Schema(description = "Reported quantity in scope (SUM WAGFMG)")
    BigDecimal reportedQuantity;

    @Schema(description = "Global backlog: MAX(0, planned - reported)")
    BigDecimal backlog;

    @Schema(description = "Completion rate: reported/planned × 100, or 0 when planned = 0")
    BigDecimal completionRate;

    @Schema(description = "Total number of orders matching the selected scope")
    long totalOrders;

    @Schema(description = "Number of orders with individual backlog > 0 and WASTTE < referenceDate")
    long overdueOrdersWithBacklog;

    @Schema(description = "Part number with the largest individual backlog in scope. Null when no positive backlog exists.")
    String highestBacklogPartNumber;

    @Schema(description = "Latest valid WARMDA in the scope (YYYYMMDD). Null when no valid reporting date exists.")
    String latestReportingDate;
}
