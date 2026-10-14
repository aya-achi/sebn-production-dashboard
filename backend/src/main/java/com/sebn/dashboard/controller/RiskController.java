package com.sebn.dashboard.controller;

import com.sebn.dashboard.dto.RiskScoreDTO;
import com.sebn.dashboard.service.RiskAnalysisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/risk")
@RequiredArgsConstructor
@Tag(name = "Risk Analysis", description = "Production risk analysis based on backlog and stock levels")
public class RiskController {

    private final RiskAnalysisService riskAnalysisService;

    @GetMapping("/analysis")
    @Operation(summary = "Get risk analysis for all parts with open orders")
    public List<RiskScoreDTO> getRiskAnalysis(
            @Parameter(description = "Filter by part number") @RequestParam(required = false) String partNumber,
            @Parameter(description = "Minimum risk level (0=LOW, 1=MEDIUM, 2=HIGH, 3=CRITICAL)") @RequestParam(required = false) Integer minRiskLevel
    ) {
        return riskAnalysisService.analyzeParts(partNumber, minRiskLevel);
    }

    @GetMapping("/analysis/{partNumber}")
    @Operation(summary = "Get risk analysis for a specific part")
    public RiskScoreDTO getRiskAnalysisByPart(
            @Parameter(description = "Part number") @PathVariable String partNumber
    ) {
        return riskAnalysisService.analyzePart(partNumber);
    }

    @GetMapping("/top-critical/{limit}")
    @Operation(summary = "Get top N critical parts")
    public List<RiskScoreDTO> getTopCritical(
            @Parameter(description = "Number of parts to return") @PathVariable int limit
    ) {
        List<RiskScoreDTO> allScores = riskAnalysisService.analyzeParts(null, 3);
        return allScores.stream()
                .limit(limit)
                .toList();
    }
}
