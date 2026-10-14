package com.sebn.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Response from AI Production Advisor")
public record AdvisorResponseDTO(
    @Schema(description = "The advisor's answer to the question")
    String answer,

    @Schema(description = "Type of advisor used", example = "RULE_BASED")
    String advisorType,

    @Schema(description = "Supporting data references")
    List<String> references,

    @Schema(description = "Confidence level", example = "HIGH")
    String confidence
) {}
