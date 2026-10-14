package com.sebn.dashboard.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * Result of a stock CSV import attempt.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Stock CSV import result with status OK | PARTIAL | ERROR")
public class StockImportResultDTO {

    @Schema(description = "OK = all rows accepted; PARTIAL = mix; ERROR = none accepted",
            allowableValues = {"OK", "PARTIAL", "ERROR"})
    String status;

    @Schema(description = "Newly inserted snapshot rows")
    int insertedCount;

    @Schema(description = "Existing snapshots updated by upsert")
    int updatedCount;

    @Schema(description = "Rows rejected by validation")
    int rejectedCount;

    @Schema(description = "Intra-file duplicate keys collapsed (last wins)")
    int duplicateCollapsedCount;

    @Schema(description = "sebn_import_log.id for this attempt", nullable = true)
    Long importLogId;

    @Schema(description = "Non-fatal warnings (e.g. warehouse codes accepted without a master list)")
    List<String> warnings;

    @Schema(description = "Rejected row details")
    List<StockImportRowErrorDTO> errors;
}
