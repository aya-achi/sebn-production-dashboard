package com.sebn.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Request for AI Production Advisor")
public record AdvisorRequestDTO(
    @NotBlank(message = "Question is required")
    @Schema(description = "Natural language question about production", example = "Which parts have the largest backlog?")
    String question
) {}
