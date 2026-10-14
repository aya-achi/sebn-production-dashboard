package com.sebn.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Builder;
import lombok.Value;

/**
 * One row in the Backlog Pareto response.
 *
 * <p><strong>Denominator note:</strong> The Pareto percentages are calculated
 * against the <em>sum of positive part-number backlogs</em>.  Because each
 * part-number backlog is clamped individually at zero before summing, this
 * total may differ from the global backlog KPI (which clamps the aggregate
 * planned − reported difference once at the end).
 */
@Value
@Builder
@Schema(description = "One part-number row in the 80% cumulative Pareto cut")
public class BacklogParetoRowDTO {

    @Schema(description = "WATENR — part number", example = "WHT003013")
    String partNumber;

    @Schema(description = "MAX(0, SUM(WAURMG) − SUM(WAGFMG)) for this part number", example = "24000.00")
    BigDecimal backlog;

    @Schema(description = "partBacklog / sumOfPositiveBacklogs × 100, rounded to 2 dp", example = "25.40")
    BigDecimal percentage;

    @Schema(description = "Running cumulative percentage in descending backlog order", example = "25.40")
    BigDecimal cumulativePercentage;
}
