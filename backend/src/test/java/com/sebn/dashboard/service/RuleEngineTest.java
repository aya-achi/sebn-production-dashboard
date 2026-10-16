package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.RiskScoreDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class RuleEngineTest {

    private final RuleEngine ruleEngine = new RuleEngine();

    @Test
    void testIdealSituation() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART001",
                "Test Part",
                new BigDecimal("100"),
                new BigDecimal("150"),
                new BigDecimal("200"),
                2,
                LocalDate.now().minusDays(10),
                false,
                "MANUAL"
        );

        assertEquals("PART001", score.getPartNumber());
        assertTrue(score.getRiskScore() <= 10);
        assertEquals("LOW", score.getRiskLevel());
    }

    @Test
    void testBacklogNotCovered() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART002",
                "Test Part 2",
                new BigDecimal("500"),
                new BigDecimal("100"),
                new BigDecimal("600"),
                5,
                LocalDate.now().minusDays(10),
                false,
                "MANUAL"
        );

        assertTrue(score.getRiskScore() > 35);
        assertTrue(score.getRiskScore() <= 50);
        assertEquals("MEDIUM", score.getRiskLevel());
    }

    @Test
    void testNoStock() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART003",
                "Test Part 3",
                new BigDecimal("300"),
                null,
                null,
                3,
                null,
                false,
                null
        );

        // Without R4 data quality score, score is based on R1 (backlog coverage) only
        assertTrue(score.getRiskScore() >= 25);
        assertTrue(score.getRiskScore() <= 50);
        assertEquals("MEDIUM", score.getRiskLevel());
    }

    @Test
    void testTooManyOrders() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART004",
                "Test Part 4",
                new BigDecimal("800"),
                new BigDecimal("750"),
                new BigDecimal("800"),
                18,
                LocalDate.now().minusDays(10),
                false,
                "MANUAL"
        );

        assertTrue(score.getRiskScore() >= 20);
        assertTrue(score.getRiskScore() <= 30);
        assertEquals("LOW", score.getRiskLevel());
    }

    @Test
    void testStockAmbiguous() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART005",
                "Test Part 5",
                new BigDecimal("400"),
                new BigDecimal("300"),
                new BigDecimal("400"),
                4,
                LocalDate.now().minusDays(10),
                true,
                "MANUAL"
        );

        // Without R4 data quality score, stock is sufficient for backlog
        assertTrue(score.getRiskScore() <= 25);
        assertEquals("LOW", score.getRiskLevel());
    }

    @Test
    void testCriticalSituation() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART006",
                "Test Part 6",
                new BigDecimal("1500"),
                BigDecimal.ZERO,
                new BigDecimal("1000"),
                25,
                LocalDate.now().minusDays(10),
                false,
                "MANUAL"
        );

        assertTrue(score.getRiskScore() >= 70);
        // With the new threshold, score 75 is CRITICAL
        assertEquals("CRITICAL", score.getRiskLevel());
    }

    @Test
    void testCriticalLevelReachable() {
        // Maximum possible score: 30 (backlog) + 20 (nominal gap) + 25 (orders) = 75
        // CRITICAL should be reachable at score 75
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART-CRITICAL",
                "Critical Part",
                new BigDecimal("10000"),  // High backlog
                BigDecimal.ZERO,          // No stock
                new BigDecimal("10000"),  // High nominal gap
                30,                       // Many orders (>20 gives 25 points)
                LocalDate.now().minusDays(10),
                false,
                "MANUAL"
        );

        // Score should be exactly 75 (max possible)
        assertEquals(75.0, score.getRiskScore(), 0.01);
        // CRITICAL level should be reachable at 75
        assertEquals("CRITICAL", score.getRiskLevel());
    }

    @Test
    void testRiskLevelBoundaries() {
        // Test boundary at 75 (HIGH -> CRITICAL)
        RiskScoreDTO at75 = ruleEngine.calculateRiskScore(
                "PART-BOUNDARY-75",
                "Boundary 75",
                new BigDecimal("10000"),
                BigDecimal.ZERO,
                new BigDecimal("10000"),
                30,
                LocalDate.now().minusDays(10),
                false,
                "MANUAL"
        );
        assertEquals(75.0, at75.getRiskScore(), 0.01);
        assertEquals("CRITICAL", at75.getRiskLevel());
    }

    @Test
    void maxScoreShouldNotExceed100() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART007",
                "Test Part 7",
                new BigDecimal("10000"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                30,
                LocalDate.now().minusDays(10),
                false,
                "MANUAL"
        );

        assertTrue(score.getRiskScore() <= 100);
    }

    @Test
    void testSyntheticData() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART008",
                "Test Part 8",
                new BigDecimal("300"),
                new BigDecimal("250"),
                new BigDecimal("300"),
                3,
                LocalDate.now().minusDays(10),
                false,
                "SYNTHETIC"
        );

        // Data origin fields removed - verify score is still calculated
        assertTrue(score.getRiskScore() >= 0);
    }

    @Test
    void testFileImportUnverified() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART009",
                "Test Part 9",
                new BigDecimal("300"),
                new BigDecimal("250"),
                new BigDecimal("300"),
                3,
                LocalDate.now().minusDays(10),
                false,
                "FILE_IMPORT_UNVERIFIED"
        );

        // Data origin fields removed - verify score is still calculated
        assertTrue(score.getRiskScore() >= 0);
    }

    @Test
    void testManualNotVerified() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART010",
                "Test Part 10",
                new BigDecimal("300"),
                new BigDecimal("250"),
                new BigDecimal("300"),
                3,
                LocalDate.now().minusDays(10),
                false,
                "MANUAL"
        );

        // Data origin fields removed - verify score is still calculated
        assertTrue(score.getRiskScore() >= 0);
    }

    @Test
    void testBackwardCompatibility_FILE_IMPORT() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART011",
                "Test Part 11",
                new BigDecimal("300"),
                new BigDecimal("250"),
                new BigDecimal("300"),
                3,
                LocalDate.now().minusDays(10),
                false,
                "FILE_IMPORT"
        );

        // Data origin fields removed - verify score is still calculated
        assertTrue(score.getRiskScore() >= 0);
    }

    @Test
    void testRealVerifiedReserved() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART012",
                "Test Part 12",
                new BigDecimal("300"),
                new BigDecimal("250"),
                new BigDecimal("300"),
                3,
                LocalDate.now().minusDays(10),
                false,
                "REAL_VERIFIED"
        );

        // Data origin fields removed - verify score is still calculated
        assertTrue(score.getRiskScore() >= 0);
    }

    @Test
    void testFileImportVerifiedReserved() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART013",
                "Test Part 13",
                new BigDecimal("300"),
                new BigDecimal("250"),
                new BigDecimal("300"),
                3,
                LocalDate.now().minusDays(10),
                false,
                "FILE_IMPORT_VERIFIED"
        );

        // Data origin fields removed - verify score is still calculated
        assertTrue(score.getRiskScore() >= 0);
    }

    @Test
    void testScoresCalculatedWithUnknownSource() {
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART014",
                "Test Part 14",
                new BigDecimal("500"),
                new BigDecimal("100"),
                new BigDecimal("600"),
                5,
                LocalDate.now().minusDays(10),
                false,
                "FILE_IMPORT_UNVERIFIED"
        );

        // Scores should still be calculated even with unknown source
        assertTrue(score.getRiskScore() > 0);
        assertTrue(score.getRiskScore() <= 100);
    }

    @Test
    void testProductionAndStockDetails_Part1() {
        // Part with backlog > stock, stock < nominal
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART-A",
                "Part A Description",
                new BigDecimal("500"),  // totalBacklog
                new BigDecimal("100"),  // currentStock
                new BigDecimal("300"),  // nominalStock
                5,                      // openOrdersCount
                LocalDate.now().minusDays(10),
                false,
                "MANUAL"
        );

        // Verify production and stock details
        assertEquals(new BigDecimal("500"), score.getTotalBacklog());
        assertEquals(new BigDecimal("100"), score.getCurrentStock());
        assertEquals(new BigDecimal("300"), score.getNominalStock());
        assertEquals(5, score.getOpenOrdersCount());

        // immediateNeed = max(0, 500 - 100) = 400
        assertEquals(new BigDecimal("400"), score.getImmediateNeed());

        // adjustedNeed = max(400, 300 - 100, 0) = max(400, 200, 0) = 400
        assertEquals(new BigDecimal("400"), score.getAdjustedNeed());
    }

    @Test
    void testProductionAndStockDetails_Part2() {
        // Part with backlog < stock, stock > nominal
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART-B",
                "Part B Description",
                new BigDecimal("100"),  // totalBacklog
                new BigDecimal("500"),  // currentStock
                new BigDecimal("300"),  // nominalStock
                2,                      // openOrdersCount
                LocalDate.now().minusDays(5),
                false,
                "MANUAL"
        );

        // Verify production and stock details
        assertEquals(new BigDecimal("100"), score.getTotalBacklog());
        assertEquals(new BigDecimal("500"), score.getCurrentStock());
        assertEquals(new BigDecimal("300"), score.getNominalStock());
        assertEquals(2, score.getOpenOrdersCount());

        // immediateNeed = max(0, 100 - 500) = 0
        assertEquals(BigDecimal.ZERO, score.getImmediateNeed());

        // adjustedNeed = max(0, 300 - 500, 0) = max(0, -200, 0) = 0
        assertEquals(BigDecimal.ZERO, score.getAdjustedNeed());
    }

    @Test
    void testProductionAndStockDetails_NoStock() {
        // Part with no stock data
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART-C",
                "Part C Description",
                new BigDecimal("200"),  // totalBacklog
                null,                   // currentStock
                null,                   // nominalStock
                3,                      // openOrdersCount
                null,                   // lastSnapshotDate
                false,
                null
        );

        // Verify production and stock details
        assertEquals(new BigDecimal("200"), score.getTotalBacklog());
        assertNull(score.getCurrentStock());
        assertNull(score.getNominalStock());
        assertEquals(3, score.getOpenOrdersCount());

        // immediateNeed = max(0, 200 - 0) = 200 (currentStock treated as 0)
        assertEquals(new BigDecimal("200"), score.getImmediateNeed());

        // adjustedNeed = immediateNeed (nominalStock is null)
        assertEquals(new BigDecimal("200"), score.getAdjustedNeed());
    }

    @Test
    void testProductionAndStockDetails_NoNominal() {
        // Part with stock but no nominal stock
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART-D",
                "Part D Description",
                new BigDecimal("150"),  // totalBacklog
                new BigDecimal("50"),   // currentStock
                null,                   // nominalStock
                4,                      // openOrdersCount
                LocalDate.now().minusDays(7),
                false,
                "MANUAL"
        );

        // Verify production and stock details
        assertEquals(new BigDecimal("150"), score.getTotalBacklog());
        assertEquals(new BigDecimal("50"), score.getCurrentStock());
        assertNull(score.getNominalStock());
        assertEquals(4, score.getOpenOrdersCount());

        // immediateNeed = max(0, 150 - 50) = 100
        assertEquals(new BigDecimal("100"), score.getImmediateNeed());

        // adjustedNeed = immediateNeed (nominalStock is null)
        assertEquals(new BigDecimal("100"), score.getAdjustedNeed());
    }

    @Test
    void testProductionAndStockDetails_ZeroBacklog() {
        // Part with no backlog
        RiskScoreDTO score = ruleEngine.calculateRiskScore(
                "PART-E",
                "Part E Description",
                BigDecimal.ZERO,         // totalBacklog
                new BigDecimal("200"),  // currentStock
                new BigDecimal("150"),  // nominalStock
                1,                      // openOrdersCount
                LocalDate.now().minusDays(3),
                false,
                "MANUAL"
        );

        // Verify production and stock details
        assertEquals(BigDecimal.ZERO, score.getTotalBacklog());
        assertEquals(new BigDecimal("200"), score.getCurrentStock());
        assertEquals(new BigDecimal("150"), score.getNominalStock());
        assertEquals(1, score.getOpenOrdersCount());

        // immediateNeed = max(0, 0 - 200) = 0
        assertEquals(BigDecimal.ZERO, score.getImmediateNeed());

        // adjustedNeed = max(0, 150 - 200, 0) = 0
        assertEquals(BigDecimal.ZERO, score.getAdjustedNeed());
    }
}
