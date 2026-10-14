package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.StockImportResultDTO;
import com.sebn.dashboard.dto.StockImportRowErrorDTO;
import com.sebn.dashboard.entity.SebnImportLog;
import com.sebn.dashboard.entity.SebnStockSnapshot;
import com.sebn.dashboard.repository.SebnImportLogRepository;
import com.sebn.dashboard.repository.SebnStockSnapshotRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for snapshot upsert semantics.
 *
 * <p>Guarantees documented here (with Mockito — no real DB transaction):
 * <ul>
 *   <li>Absent {@code nominal_stock} does not call {@code setNominalStock} on update.</li>
 *   <li>Present numeric {@code nominal_stock} updates the existing value.</li>
 *   <li>If {@code save} fails mid-loop, the exception propagates (Spring {@code @Transactional}
 *       on the real bean rolls back all snapshot + success-log writes; verified by integration
 *       when MySQL is available).</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class StockImportPersistenceServiceTest {

    @Mock SebnStockSnapshotRepository stockSnapshotRepository;
    @Mock SebnImportLogRepository importLogRepository;

    @InjectMocks
    StockImportPersistenceService persistenceService;

    @BeforeEach
    void stubLog() {
        lenient().when(importLogRepository.save(any(SebnImportLog.class))).thenAnswer(invocation -> {
            SebnImportLog log = invocation.getArgument(0);
            log.setId(99L);
            return log;
        });
    }

    @Test
    void upsert_withoutNominalColumn_preservesExistingNominalStock() {
        SebnStockSnapshot existing = baseExisting();
        existing.setNominalStock(new BigDecimal("77.00"));

        when(stockSnapshotRepository.findByPartNumberAndSnapshotDateAndWarehouseCode(
                        eq("PN-1"), eq(LocalDate.of(2026, 10, 12)), eq("")))
                .thenReturn(Optional.of(existing));
        when(stockSnapshotRepository.save(any(SebnStockSnapshot.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        StockImportService.AcceptedRow row = new StockImportService.AcceptedRow(
                "PN-1",
                LocalDate.of(2026, 10, 12),
                "",
                new BigDecimal("50"),
                false,
                null,
                2);

        StockImportResultDTO result = persistenceService.persistAccepted(
                outcome(row), "OK", "stock.csv", "tester", "FILE_IMPORT", null);

        assertThat(result.getUpdatedCount()).isEqualTo(1);
        assertThat(existing.getCurrentStock()).isEqualByComparingTo("50");
        assertThat(existing.getNominalStock()).isEqualByComparingTo("77.00");
        assertThat(existing.getSource()).isEqualTo("FILE_IMPORT");
    }

    @Test
    void upsert_withValidNominal_updatesNominalStock() {
        SebnStockSnapshot existing = baseExisting();
        existing.setNominalStock(new BigDecimal("77.00"));

        when(stockSnapshotRepository.findByPartNumberAndSnapshotDateAndWarehouseCode(
                        eq("PN-1"), eq(LocalDate.of(2026, 10, 12)), eq("")))
                .thenReturn(Optional.of(existing));
        when(stockSnapshotRepository.save(any(SebnStockSnapshot.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        StockImportService.AcceptedRow row = new StockImportService.AcceptedRow(
                "PN-1",
                LocalDate.of(2026, 10, 12),
                "",
                new BigDecimal("50"),
                true,
                new BigDecimal("100"),
                2);

        persistenceService.persistAccepted(outcome(row), "OK", "stock.csv", "tester", "FILE_IMPORT", null);

        assertThat(existing.getNominalStock()).isEqualByComparingTo("100");
    }

    @Test
    void insert_withoutNominal_leavesNominalNull() {
        when(stockSnapshotRepository.findByPartNumberAndSnapshotDateAndWarehouseCode(
                        any(), any(), any()))
                .thenReturn(Optional.empty());
        when(stockSnapshotRepository.save(any(SebnStockSnapshot.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        StockImportService.AcceptedRow row = new StockImportService.AcceptedRow(
                "PN-1",
                LocalDate.of(2026, 10, 12),
                "",
                new BigDecimal("10"),
                false,
                null,
                2);

        StockImportResultDTO result = persistenceService.persistAccepted(
                outcome(row), "OK", "stock.csv", null, "FILE_IMPORT", null);

        assertThat(result.getInsertedCount()).isEqualTo(1);
        verify(stockSnapshotRepository).save(org.mockito.ArgumentMatchers.argThat(
                snap -> snap.getNominalStock() == null
                        && snap.getCurrentStock().compareTo(new BigDecimal("10")) == 0));
    }

    @Test
    void midImportSaveFailure_propagates_andSkipsSuccessLog() {
        when(stockSnapshotRepository.findByPartNumberAndSnapshotDateAndWarehouseCode(
                        any(), any(), any()))
                .thenReturn(Optional.empty());
        when(stockSnapshotRepository.save(any(SebnStockSnapshot.class)))
                .thenThrow(new RuntimeException("SQL failure on first row"));

        StockImportService.AcceptedRow row = new StockImportService.AcceptedRow(
                "PN-1",
                LocalDate.of(2026, 10, 12),
                "",
                new BigDecimal("10"),
                false,
                null,
                2);

        assertThatThrownBy(() -> persistenceService.persistAccepted(
                        outcome(row), "OK", "stock.csv", "tester", "FILE_IMPORT", null))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("SQL failure");

        verify(importLogRepository, never()).save(any());
        verify(stockSnapshotRepository, times(1)).save(any());
    }

    private static SebnStockSnapshot baseExisting() {
        SebnStockSnapshot existing = new SebnStockSnapshot();
        existing.setId(7L);
        existing.setPartNumber("PN-1");
        existing.setSnapshotDate(LocalDate.of(2026, 10, 12));
        existing.setWarehouseCode("");
        existing.setCurrentStock(new BigDecimal("1.00"));
        existing.setSource("MANUAL");
        return existing;
    }

    private static StockImportService.ParseOutcome outcome(StockImportService.AcceptedRow row) {
        Map<String, StockImportService.AcceptedRow> accepted = new LinkedHashMap<>();
        accepted.put(row.partNumber() + "|" + row.snapshotDate() + "|" + row.warehouseCode(), row);
        return new StockImportService.ParseOutcome(
                accepted,
                List.<StockImportRowErrorDTO>of(),
                List.of(),
                0);
    }
}
