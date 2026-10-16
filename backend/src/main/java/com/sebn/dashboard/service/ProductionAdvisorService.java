package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.*;
import com.sebn.dashboard.entity.SebnStockSnapshot;
import com.sebn.dashboard.entity.WaoOrder;
import com.sebn.dashboard.repository.SebnStockSnapshotRepository;
import com.sebn.dashboard.repository.WaoOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProductionAdvisorService {

    private final WaoOrderRepository orderRepository;
    private final SebnStockSnapshotRepository stockSnapshotRepository;
    private final RiskAnalysisService riskAnalysisService;
    private final ProductionPlanningService productionPlanningService;

    private static final String ADVISOR_TYPE = "RULE_BASED";

    public AdvisorResponseDTO answerQuestion(AdvisorRequestDTO request) {
        String question = request.question().toLowerCase().trim();
        log.info("Processing advisor question: {}", request.question());

        try {
            // Backlog-related questions
            if (question.contains("backlog") && (question.contains("largest") || question.contains("top") || question.contains("most"))) {
                return getLargestBacklogParts();
            }

            // Stock-related questions
            if (question.contains("stock") && (question.contains("insufficient") || question.contains("below") || question.contains("nominal"))) {
                return getInsufficientStockParts();
            }

            // Risk-related questions
            if (question.contains("risk") && (question.contains("high") || question.contains("critical"))) {
                return getHighRiskParts();
            }

            // "Most attention" questions - prioritize risk score as the criterion
            if (question.contains("attention") && (question.contains("most") || question.contains("need") || question.contains("require"))) {
                return getHighRiskParts();
            }

            // Adjusted need questions
            if (question.contains("adjusted need") || (question.contains("need") && question.contains("greatest"))) {
                return getHighestAdjustedNeed();
            }

            // Planned vs reported questions
            if (question.contains("planned") && question.contains("reported")) {
                return getPlannedVsReportedSummary();
            }

            // Explain risk score
            if (question.contains("explain") && question.contains("risk")) {
                return explainRiskScore(question);
            }

            // Default response
            return createGenericResponse(question);

        } catch (Exception e) {
            log.error("Error processing advisor question", e);
            return createErrorResponse();
        }
    }

    private AdvisorResponseDTO getLargestBacklogParts() {
        List<Map.Entry<String, Long>> backlogByPart = orderRepository.findAll().stream()
            .filter(o -> !"50".equals(o.getWastat()))
            .collect(Collectors.groupingBy(WaoOrder::getWatenr))
            .entrySet().stream()
            .map(entry -> {
                String partNumber = entry.getKey();
                long totalBacklog = entry.getValue().stream()
                    .mapToLong(o -> Math.max(0,
                        KpiCalculator.nullToZero(o.getWaurmg()).longValue() -
                        KpiCalculator.nullToZero(o.getWagfmg()).longValue()))
                    .sum();
                return Map.entry(partNumber, totalBacklog);
            })
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(5)
            .toList();

        if (backlogByPart.isEmpty()) {
            return new AdvisorResponseDTO(
                "No backlog data is currently available in the system.",
                ADVISOR_TYPE,
                List.of(),
                "LOW"
            );
        }

        StringBuilder answer = new StringBuilder("The parts with the largest production backlog are:\n\n");

        for (int i = 0; i < backlogByPart.size(); i++) {
            Map.Entry<String, Long> entry = backlogByPart.get(i);
            answer.append(String.format("%d. %s: %,d units\n", i + 1, entry.getKey(), entry.getValue()));
        }

        answer.append("\nThese parts require immediate production attention to reduce the overall backlog.");

        return new AdvisorResponseDTO(
            answer.toString(),
            ADVISOR_TYPE,
            List.of(), // No separate references needed - data is in the main answer
            "HIGH"
        );
    }

    private AdvisorResponseDTO getInsufficientStockParts() {
        // Use latest snapshot per part to avoid aggregating historical data
        List<SebnStockSnapshot> latestSnapshots = stockSnapshotRepository.findLatestSnapshotPerPart();

        List<SebnStockSnapshot> insufficientStock = latestSnapshots.stream()
            .filter(s -> s.getNominalStock() != null && s.getCurrentStock().compareTo(s.getNominalStock()) < 0)
            .sorted(Comparator
                .comparing((SebnStockSnapshot s) -> s.getNominalStock().subtract(s.getCurrentStock()), Comparator.reverseOrder())
                .thenComparing(SebnStockSnapshot::getPartNumber))
            .limit(5)
            .toList();

        if (insufficientStock.isEmpty()) {
            return new AdvisorResponseDTO(
                "All parts currently meet or exceed their nominal stock levels.",
                ADVISOR_TYPE,
                List.of(),
                "HIGH"
            );
        }

        StringBuilder answer = new StringBuilder("The parts with insufficient stock relative to nominal are:\n\n");

        for (int i = 0; i < insufficientStock.size(); i++) {
            SebnStockSnapshot s = insufficientStock.get(i);
            BigDecimal gap = s.getNominalStock().subtract(s.getCurrentStock());
            double gapPercent = gap.doubleValue() / s.getNominalStock().doubleValue() * 100;
            answer.append(String.format("%d. %s: Current %,d / Nominal %,d (%.1f%% below)\n",
                i + 1, s.getPartNumber(), s.getCurrentStock().longValue(), s.getNominalStock().longValue(), gapPercent));
        }

        answer.append("\nConsider increasing production for these parts to reach nominal stock levels.");

        return new AdvisorResponseDTO(
            answer.toString(),
            ADVISOR_TYPE,
            List.of(), // No separate references needed - data is in the main answer
            "HIGH"
        );
    }

    private AdvisorResponseDTO getHighRiskParts() {
        List<RiskScoreDTO> riskScores = riskAnalysisService.analyzeParts(null, null);

        List<RiskScoreDTO> highRisk = riskScores.stream()
            .filter(r -> "HIGH".equals(r.getRiskLevel()) || "CRITICAL".equals(r.getRiskLevel()))
            .sorted(Comparator.comparingDouble(RiskScoreDTO::getRiskScore).reversed())
            .limit(5)
            .toList();

        if (highRisk.isEmpty()) {
            return new AdvisorResponseDTO(
                "No parts are currently flagged as HIGH or CRITICAL risk.",
                ADVISOR_TYPE,
                List.of(),
                "HIGH"
            );
        }

        StringBuilder answer = new StringBuilder("The parts requiring the most attention based on risk analysis are:\n\n");

        for (int i = 0; i < highRisk.size(); i++) {
            RiskScoreDTO r = highRisk.get(i);
            String mainReason = (r.getFactors() == null || r.getFactors().isEmpty()) ? "Unknown" : r.getFactors().get(0).getName();
            answer.append(String.format("%d. %s: Risk %.1f (%s) - Main reason: %s\n",
                i + 1, r.getPartNumber(), r.getRiskScore(), r.getRiskLevel(), mainReason));
        }

        answer.append("\nReview the Risk Analysis page for detailed factors and recommendations.");

        return new AdvisorResponseDTO(
            answer.toString(),
            ADVISOR_TYPE,
            List.of(), // No separate references needed - data is in the main answer
            "HIGH"
        );
    }

    private AdvisorResponseDTO getHighestAdjustedNeed() {
        List<ProductionNeedDTO> productionNeeds = productionPlanningService.calculateImmediateNeeds();

        if (productionNeeds.isEmpty()) {
            return new AdvisorResponseDTO(
                "No production needs data is currently available.",
                ADVISOR_TYPE,
                List.of(),
                "LOW"
            );
        }

        // Get top 5 by adjusted need
        List<ProductionNeedDTO> topNeeds = productionNeeds.stream()
            .filter(p -> p.getAdjustedNeed() != null && p.getAdjustedNeed().compareTo(BigDecimal.ZERO) > 0)
            .sorted(Comparator.comparing(ProductionNeedDTO::getAdjustedNeed).reversed())
            .limit(5)
            .toList();

        if (topNeeds.isEmpty()) {
            return new AdvisorResponseDTO(
                "All parts currently have sufficient stock and no immediate production needs.",
                ADVISOR_TYPE,
                List.of(),
                "HIGH"
            );
        }

        StringBuilder answer = new StringBuilder("The references with the greatest adjusted need are:\n\n");

        for (int i = 0; i < topNeeds.size(); i++) {
            ProductionNeedDTO need = topNeeds.get(i);
            answer.append(String.format("%d. %s: Adjusted need %,d units (Current stock: %,d, Backlog: %,d)\n",
                i + 1, need.getPartNumber(), need.getAdjustedNeed().longValue(),
                need.getCurrentStock() != null ? need.getCurrentStock().longValue() : 0,
                need.getTotalBacklog() != null ? need.getTotalBacklog().longValue() : 0));
        }

        answer.append("\nAdjusted need represents the maximum of immediate backlog gap and nominal stock gap.");

        return new AdvisorResponseDTO(
            answer.toString(),
            ADVISOR_TYPE,
            List.of(), // No separate references needed - data is in the main answer
            "HIGH"
        );
    }

    private AdvisorResponseDTO getPlannedVsReportedSummary() {
        List<WaoOrder> orders = orderRepository.findAll();

        long totalPlanned = orders.stream()
            .mapToLong(o -> KpiCalculator.nullToZero(o.getWaurmg()).longValue())
            .sum();
        long totalReported = orders.stream()
            .mapToLong(o -> KpiCalculator.nullToZero(o.getWagfmg()).longValue())
            .sum();
        long totalBacklog = orders.stream()
            .filter(o -> !"50".equals(o.getWastat()))
            .mapToLong(o -> Math.max(0,
                KpiCalculator.nullToZero(o.getWaurmg()).longValue() -
                KpiCalculator.nullToZero(o.getWagfmg()).longValue()))
            .sum();
        double completionRate = totalPlanned > 0 ? (totalReported * 100.0 / totalPlanned) : 0;

        String answer = String.format(
            "Production Summary:\n\n" +
            "• Total Planned Quantity: %,d units\n" +
            "• Total Reported Quantity: %,d units\n" +
            "• Completion Rate: %.1f%%\n" +
            "• Remaining Backlog: %,d units\n\n" +
            "This summary covers all production orders in the system.",
            totalPlanned, totalReported, completionRate, totalBacklog
        );

        return new AdvisorResponseDTO(
            answer,
            ADVISOR_TYPE,
            List.of(), // No separate references needed - data is in the main answer
            "HIGH"
        );
    }

    private AdvisorResponseDTO explainRiskScore(String question) {
        // Try to extract part number from question
        String partNumber = extractPartNumber(question);

        if (partNumber == null) {
            return new AdvisorResponseDTO(
                "To explain a risk score, please specify the part number. Example: 'Explain why PART-123 has a high risk score.'",
                ADVISOR_TYPE,
                List.of(),
                "LOW"
            );
        }

        List<RiskScoreDTO> riskScores = riskAnalysisService.analyzeParts(null, null);

        Optional<RiskScoreDTO> riskOpt = riskScores.stream()
            .filter(r -> r.getPartNumber() != null && r.getPartNumber().equalsIgnoreCase(partNumber))
            .findFirst();

        if (riskOpt.isEmpty()) {
            return new AdvisorResponseDTO(
                String.format("Part %s was not found in the risk analysis data.", partNumber),
                ADVISOR_TYPE,
                List.of(),
                "LOW"
            );
        }

        RiskScoreDTO risk = riskOpt.get();
        StringBuilder answer = new StringBuilder(String.format("Risk Analysis for %s:\n\n", partNumber));
        answer.append(String.format("• Risk Score: %.1f / 100\n", risk.getRiskScore()));
        answer.append(String.format("• Risk Level: %s\n\n", risk.getRiskLevel()));

        if (risk.getFactors() != null && !risk.getFactors().isEmpty()) {
            answer.append("Risk Factors:\n");
            for (RiskFactorDTO factor : risk.getFactors()) {
                answer.append(String.format("• %s: %.1f points (%s)\n",
                    factor.getName(), factor.getContribution() != null ? factor.getContribution() : 0, factor.getDescription()));
            }
        }

        if (risk.getRecommendations() != null && !risk.getRecommendations().isEmpty()) {
            answer.append("\nRecommendations:\n");
            for (String rec : risk.getRecommendations()) {
                answer.append(String.format("• %s\n", rec));
            }
        }

        return new AdvisorResponseDTO(
            answer.toString(),
            ADVISOR_TYPE,
            List.of(), // No separate references needed - data is in the main answer
            "HIGH"
        );
    }

    private String extractPartNumber(String question) {
        // Try to find a pattern that looks like a part number (alphanumeric with hyphens)
        String[] words = question.split("\\s+");
        for (String word : words) {
            if (word.matches("[A-Za-z0-9-]+") && word.length() > 2) {
                return word.replaceAll("[^A-Za-z0-9-]", "");
            }
        }
        return null;
    }

    private AdvisorResponseDTO createGenericResponse(String question) {
        return new AdvisorResponseDTO(
            String.format(
                "I can help you with questions about:\n" +
                "• Backlog: 'Which parts have the largest backlog?'\n" +
                "• Stock: 'Which parts have insufficient stock?'\n" +
                "• Risk: 'Which parts need the most attention?'\n" +
                "• Production needs: 'Which references have the greatest adjusted need?'\n" +
                "• Production summary: 'Summarize planned versus reported production'\n" +
                "• Risk explanation: 'Explain why [part number] has a high risk score'\n\n" +
                "Please try rephrasing your question or use one of the examples above.",
                question
            ),
            ADVISOR_TYPE,
            List.of(),
            "MEDIUM"
        );
    }

    private AdvisorResponseDTO createErrorResponse() {
        return new AdvisorResponseDTO(
            "I encountered an error processing your question. Please try again or contact support if the issue persists.",
            ADVISOR_TYPE,
            List.of(),
            "LOW"
        );
    }
}
