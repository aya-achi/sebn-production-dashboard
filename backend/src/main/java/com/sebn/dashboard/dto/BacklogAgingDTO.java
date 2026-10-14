package com.sebn.dashboard.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Builder;
import lombok.Value;

/**
 * Backlog aging response from GET /api/dashboard/backlog-aging.
 *
 * <p>The reference date is the latest valid WARMDA present in the dataset
 * (not the server clock). All orders with backlog > 0 are bucketed by
 * how many days WASTTE (planned end date) is before the reference date.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Backlog broken down by how many days the planned end date is overdue")
public class BacklogAgingDTO {

    @Schema(description = "Reference date used for age calculation (YYYYMMDD). Derived from MAX(WARMDA) in the dataset.")
    String referenceDate;

    @Schema(description = "Total count of orders with backlog > 0 in the selected scope")
    long totalOrdersWithBacklog;

    @Schema(description = "Orders whose planned end date is on or after the reference date")
    AgingBucket notDue;

    @Schema(description = "Orders overdue by 1 to 3 days")
    AgingBucket overdue1To3Days;

    @Schema(description = "Orders overdue by 4 to 7 days")
    AgingBucket overdue4To7Days;

    @Schema(description = "Orders overdue by more than 7 days")
    AgingBucket overdueMoreThan7Days;

    @Schema(description = "Orders with a missing or invalid planned end date (WASTTE)")
    AgingBucket unknownDueDate;

    @Value
    @Builder
    @Schema(description = "Order count and total backlog quantity for one aging bucket")
    public static class AgingBucket {
        long orderCount;
        BigDecimal backlogQuantity;
    }
}
