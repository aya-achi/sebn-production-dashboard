package com.sebn.dashboard.controller;

import com.sebn.dashboard.dto.AdvisorRequestDTO;
import com.sebn.dashboard.dto.AdvisorResponseDTO;
import com.sebn.dashboard.service.ProductionAdvisorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/advisor")
@RequiredArgsConstructor
@Tag(name = "AI Production Advisor", description = "Natural language Q&A for production insights")
public class AdvisorController {

    private final ProductionAdvisorService advisorService;

    @PostMapping("/ask")
    @Operation(summary = "Ask a production question", description = "Submit a natural language question about production, stock, or risk")
    public ResponseEntity<AdvisorResponseDTO> askQuestion(@Valid @RequestBody AdvisorRequestDTO request) {
        AdvisorResponseDTO response = advisorService.answerQuestion(request);
        return ResponseEntity.ok(response);
    }
}
