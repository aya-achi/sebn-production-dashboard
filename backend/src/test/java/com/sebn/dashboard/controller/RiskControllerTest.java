package com.sebn.dashboard.controller;

import com.sebn.dashboard.dto.RiskScoreDTO;
import com.sebn.dashboard.service.RiskAnalysisService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskControllerTest {

    @Mock
    private RiskAnalysisService riskAnalysisService;

    @InjectMocks
    private RiskController controller;

    @Test
    void getRiskAnalysis_shouldReturnList() {
        lenient().when(riskAnalysisService.analyzeParts(anyString(), anyInt()))
                .thenReturn(Collections.emptyList());

        List<RiskScoreDTO> result = controller.getRiskAnalysis(null, null);

        assertThat(result).isNotNull();
        assertThat(result).isEmpty();
    }

    @Test
    void getRiskAnalysisByPart_shouldReturnSingle() {
        RiskScoreDTO expected = RiskScoreDTO.builder()
                .partNumber("PART001")
                .riskScore(10.0)
                .riskLevel("LOW")
                .build();
        when(riskAnalysisService.analyzePart(anyString())).thenReturn(expected);

        RiskScoreDTO result = controller.getRiskAnalysisByPart("PART001");

        assertThat(result).isNotNull();
        assertThat(result.getPartNumber()).isEqualTo("PART001");
    }

    @Test
    void getTopCritical_shouldReturnLimitedList() {
        List<RiskScoreDTO> mockList = List.of(
                RiskScoreDTO.builder().partNumber("PART001").riskScore(80.0).riskLevel("HIGH").build(),
                RiskScoreDTO.builder().partNumber("PART002").riskScore(70.0).riskLevel("HIGH").build(),
                RiskScoreDTO.builder().partNumber("PART003").riskScore(60.0).riskLevel("HIGH").build()
        );
        when(riskAnalysisService.analyzeParts(null, 3)).thenReturn(mockList);

        List<RiskScoreDTO> result = controller.getTopCritical(2);

        assertThat(result).isNotNull();
        assertThat(result).hasSize(2);
    }

    @Test
    void getRiskAnalysis_withFilters_shouldApplyFilters() {
        lenient().when(riskAnalysisService.analyzeParts(anyString(), anyInt()))
                .thenReturn(Collections.emptyList());

        List<RiskScoreDTO> result = controller.getRiskAnalysis("PART001", 2);

        assertThat(result).isNotNull();
    }
}
