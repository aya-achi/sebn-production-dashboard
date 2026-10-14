package com.sebn.dashboard.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Value;

/**
 * One rejected or problematic CSV row from a stock import.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Per-row stock import error")
public class StockImportRowErrorDTO {

    @Schema(description = "1-based CSV line number (including header as line 1)")
    int line;

    @Schema(description = "Part number from the row, when available", nullable = true)
    String partNumber;

    @Schema(description = "Human-readable rejection reason")
    String reason;
}
