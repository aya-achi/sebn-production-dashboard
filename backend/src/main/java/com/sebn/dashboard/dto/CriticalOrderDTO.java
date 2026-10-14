package com.sebn.dashboard.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Builder;
import lombok.Value;

/**
 * A single order entry in the critical-orders list.
 * Only orders with backlog > 0 are included.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "One critical order with remaining backlog and overdue status")
public class CriticalOrderDTO {

    @Schema(description = "WAAUNR — order number")
    String orderNumber;

    @Schema(description = "WATENR — part number")
    String partNumber;

    @Schema(description = "WASTTE — planned end date (YYYYMMDD). Null when not available.")
    String plannedEndDate;

    @Schema(description = "WAURMG — planned quantity")
    BigDecimal plannedQuantity;

    @Schema(description = "WAGFMG — reported quantity")
    BigDecimal reportedQuantity;

    @Schema(description = "MAX(0, WAURMG - WAGFMG)")
    BigDecimal backlog;

    @Schema(description = "Completion rate: reported/planned × 100, or 0 when planned = 0")
    BigDecimal completionRate;

    @Schema(description = "WASTAT — order status")
    String status;

    @Schema(description = "Number of calendar days WASTTE is before the reference date. 0 when not yet due. Null when WASTTE is invalid.")
    Integer daysOverdue;

    @Schema(description = "True when WASTTE is a valid date and is strictly before the reference date")
    boolean overdue;
}
