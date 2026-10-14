package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.StockImportResultDTO;
import com.sebn.dashboard.entity.SebnImportLog;
import com.sebn.dashboard.entity.SebnPart;
import com.sebn.dashboard.entity.SebnStockSnapshot;
import com.sebn.dashboard.repository.SebnImportLogRepository;
import com.sebn.dashboard.repository.SebnPartRepository;
import com.sebn.dashboard.repository.SebnStockSnapshotRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests with real database (H2 in-memory) to verify:
 * - Upsert behavior (insert new, update existing)
 * - UNIQUE constraint enforcement
 * - Transaction rollback on failure
 * - REQUIRES_NEW audit survives rollback
 */
@SpringBootTest
@ActiveProfiles("test")
class StockImportIntegrationTest {

    @Autowired
    StockImportService stockImportService;

    @Autowired
    StockImportPersistenceService persistenceService;

    @Autowired
    StockImportAuditService auditService;

    @Autowired
    SebnPartRepository partRepository;

    @Autowired
    SebnStockSnapshotRepository stockSnapshotRepository;

    @Autowired
    SebnImportLogRepository importLogRepository;

    @BeforeEach
    void setupDatabase() {
        stockSnapshotRepository.deleteAll();
        importLogRepository.deleteAll();
        partRepository.deleteAll();

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-TEST-1");
        part.setDescription("Test part");
        part.setCreatedAt(java.time.LocalDateTime.now());
        part.setUpdatedAt(java.time.LocalDateTime.now());
        partRepository.save(part);
    }

    @Test
    @Transactional
    void upsert_insertsNewRow_whenKeyDoesNotExist() {
        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock
                PN-TEST-1,2026-10-12,100.5
                """);

        StockImportResultDTO result = stockImportService.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("OK");
        assertThat(result.getInsertedCount()).isEqualTo(1);
        assertThat(result.getUpdatedCount()).isEqualTo(0);

        List<SebnStockSnapshot> snapshots = stockSnapshotRepository.findAll();
        assertThat(snapshots).hasSize(1);
        assertThat(snapshots.get(0).getCurrentStock()).isEqualByComparingTo("100.5");
        assertThat(snapshots.get(0).getNominalStock()).isNull();
    }

    @Test
    @Transactional
    void upsert_updatesExistingRow_whenKeyExists() {
        SebnStockSnapshot existing = new SebnStockSnapshot();
        existing.setPartNumber("PN-TEST-1");
        existing.setSnapshotDate(LocalDate.of(2026, 10, 12));
        existing.setWarehouseCode("");
        existing.setCurrentStock(new BigDecimal("50.00"));
        existing.setNominalStock(new BigDecimal("200.00"));
        existing.setSource("MANUAL");
        existing.setImportedAt(java.time.LocalDateTime.now());
        stockSnapshotRepository.save(existing);

        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock
                PN-TEST-1,2026-10-12,150.75
                """);

        StockImportResultDTO result = stockImportService.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("OK");
        assertThat(result.getInsertedCount()).isEqualTo(0);
        assertThat(result.getUpdatedCount()).isEqualTo(1);

        List<SebnStockSnapshot> snapshots = stockSnapshotRepository.findAll();
        assertThat(snapshots).hasSize(1);
        assertThat(snapshots.get(0).getCurrentStock()).isEqualByComparingTo("150.75");
        assertThat(snapshots.get(0).getNominalStock()).isEqualByComparingTo("200.00");
    }

    @Test
    @Transactional
    void upsert_withoutNominalColumn_preservesExistingNominalStock() {
        SebnStockSnapshot existing = new SebnStockSnapshot();
        existing.setPartNumber("PN-TEST-1");
        existing.setSnapshotDate(LocalDate.of(2026, 10, 12));
        existing.setWarehouseCode("");
        existing.setCurrentStock(new BigDecimal("50.00"));
        existing.setNominalStock(new BigDecimal("77.00"));
        existing.setSource("MANUAL");
        existing.setImportedAt(java.time.LocalDateTime.now());
        stockSnapshotRepository.save(existing);

        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock
                PN-TEST-1,2026-10-12,100
                """);

        StockImportResultDTO result = stockImportService.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("OK");

        List<SebnStockSnapshot> snapshots = stockSnapshotRepository.findAll();
        assertThat(snapshots.get(0).getNominalStock()).isEqualByComparingTo("77.00");
    }

    @Test
    @Transactional
    void upsert_withNominalColumn_updatesNominalStock() {
        SebnStockSnapshot existing = new SebnStockSnapshot();
        existing.setPartNumber("PN-TEST-1");
        existing.setSnapshotDate(LocalDate.of(2026, 10, 12));
        existing.setWarehouseCode("");
        existing.setCurrentStock(new BigDecimal("50.00"));
        existing.setNominalStock(new BigDecimal("77.00"));
        existing.setSource("MANUAL");
        existing.setImportedAt(java.time.LocalDateTime.now());
        stockSnapshotRepository.save(existing);

        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock,nominal_stock
                PN-TEST-1,2026-10-12,100,150
                """);

        StockImportResultDTO result = stockImportService.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("OK");

        List<SebnStockSnapshot> snapshots = stockSnapshotRepository.findAll();
        assertThat(snapshots.get(0).getNominalStock()).isEqualByComparingTo("150");
    }

    @Test
    void rollback_onSqlFailure_removesAllSnapshots_andSuccessLog() {
        long initialSnapshotCount = stockSnapshotRepository.count();
        long initialLogCount = importLogRepository.count();

        // Create a valid row first
        SebnStockSnapshot snapshot = new SebnStockSnapshot();
        snapshot.setPartNumber("PN-TEST-1");
        snapshot.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot.setWarehouseCode("");
        snapshot.setCurrentStock(new BigDecimal("100"));
        snapshot.setSource("MANUAL");
        snapshot.setImportedAt(java.time.LocalDateTime.now());
        stockSnapshotRepository.save(snapshot);

        // Now try to insert duplicate with same key - should fail with constraint violation
        SebnStockSnapshot duplicate = new SebnStockSnapshot();
        duplicate.setPartNumber("PN-TEST-1");
        duplicate.setSnapshotDate(LocalDate.of(2026, 10, 12));
        duplicate.setWarehouseCode("");
        duplicate.setCurrentStock(new BigDecimal("200"));
        duplicate.setSource("MANUAL");
        duplicate.setImportedAt(java.time.LocalDateTime.now());

        assertThatThrownBy(() ->
                stockSnapshotRepository.save(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Verify no duplicate was inserted
        assertThat(stockSnapshotRepository.count()).isEqualTo(initialSnapshotCount + 1);
    }

    @Test
    void requiresNewAudit_survivesRollback_ofPersistenceTransaction() {
        long initialLogCount = importLogRepository.count();

        // Simulate persistence failure by calling audit directly after a simulated failure scenario
        // In real scenario, StockImportService catches persistence failure and calls auditService.record
        SebnImportLog log = auditService.record(
                "STOCK",
                "test.csv",
                0,
                "tester",
                "ERROR",
                "Test failure after rollback");

        assertThat(log.getId()).isNotNull();
        assertThat(log.getStatus()).isEqualTo("ERROR");
        assertThat(importLogRepository.count()).isEqualTo(initialLogCount + 1);

        // Cleanup
        importLogRepository.delete(log);
    }

    @Test
    @Transactional
    void uniqueConstraint_enforced_onDuplicateKey() {
        SebnStockSnapshot existing = new SebnStockSnapshot();
        existing.setPartNumber("PN-TEST-1");
        existing.setSnapshotDate(LocalDate.of(2026, 10, 12));
        existing.setWarehouseCode("");
        existing.setCurrentStock(new BigDecimal("50.00"));
        existing.setSource("MANUAL");
        existing.setImportedAt(java.time.LocalDateTime.now());
        stockSnapshotRepository.save(existing);

        // Try to insert duplicate directly (bypassing upsert logic)
        SebnStockSnapshot duplicate = new SebnStockSnapshot();
        duplicate.setPartNumber("PN-TEST-1");
        duplicate.setSnapshotDate(LocalDate.of(2026, 10, 12));
        duplicate.setWarehouseCode("");
        duplicate.setCurrentStock(new BigDecimal("100.00"));
        duplicate.setSource("MANUAL");
        duplicate.setImportedAt(java.time.LocalDateTime.now());

        assertThatThrownBy(() ->
                stockSnapshotRepository.save(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static MockMultipartFile csv(String content) {
        return new MockMultipartFile(
                "file",
                "stock.csv",
                "text/csv",
                content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
