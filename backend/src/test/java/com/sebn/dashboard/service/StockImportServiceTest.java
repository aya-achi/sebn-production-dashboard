package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.StockImportResultDTO;
import com.sebn.dashboard.entity.SebnImportLog;
import com.sebn.dashboard.exception.BadRequestException;
import com.sebn.dashboard.repository.SebnPartRepository;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StockImportServiceTest {

    @Mock SebnPartRepository partRepository;
    @Mock StockImportPersistenceService persistenceService;
    @Mock StockImportAuditService auditService;
    @Mock StockSourceValidationService sourceValidationService;

    StockImportService service;

    @BeforeEach
    void setup() {
        service = new StockImportService(partRepository, persistenceService, auditService, sourceValidationService);

        when(auditService.record(anyString(), any(), any(), any(), anyString(), anyString()))
                .thenAnswer(invocation -> {
                    SebnImportLog log = new SebnImportLog();
                    log.setId(42L);
                    log.setStatus(invocation.getArgument(4));
                    return log;
                });
        // Stub source validation to return default source with no warning
        when(sourceValidationService.validate(anyString(), isNull()))
                .thenReturn(new StockSourceValidationService.ValidationResult("FILE_IMPORT_UNVERIFIED", null));
        when(sourceValidationService.validate(anyString(), anyString()))
                .thenReturn(new StockSourceValidationService.ValidationResult("FILE_IMPORT_UNVERIFIED", null));
    }

    @Test
    void emptyFile_throwsBadRequest_andDoesNotPersist() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.csv", "text/csv", new byte[0]);

        assertThatThrownBy(() -> service.importCsv(file, "tester", null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("empty");

        verify(persistenceService, never()).persistAccepted(any(), anyString(), any(), any(), any(), any());
        verify(auditService, never()).record(anyString(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void invalidDate_isRejected_statusError_audited() {
        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock
                PN-1,2026/10/12,10
                """);

        StockImportResultDTO result = service.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("ERROR");
        assertThat(result.getRejectedCount()).isEqualTo(1);
        assertThat(result.getErrors().get(0).getReason()).contains("YYYY-MM-DD");
        assertThat(result.getImportLogId()).isEqualTo(42L);
        verify(persistenceService, never()).persistAccepted(any(), anyString(), any(), any(), any(), any());
        verify(auditService).record(
                eq("STOCK"), any(), eq(0), eq("tester"), eq("ERROR"), anyString());
    }

    @Test
    void negativeQuantity_isRejected() {
        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock
                PN-1,2026-10-12,-5
                """);

        StockImportResultDTO result = service.importCsv(file, null, null);

        assertThat(result.getStatus()).isEqualTo("ERROR");
        assertThat(result.getErrors().get(0).getReason()).contains("current_stock must be >= 0");
        verify(persistenceService, never()).persistAccepted(any(), anyString(), any(), any(), any(), any());
    }

    @Test
    void unknownPart_isRejected_withoutCreatingPart() {
        when(partRepository.findExistingPartNumbers(anyCollection())).thenReturn(Set.of());

        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock
                UNKNOWN-PN,2026-10-12,12.5
                """);

        StockImportResultDTO result = service.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("ERROR");
        assertThat(result.getErrors().get(0).getReason()).contains("Unknown part_number");
        verify(persistenceService, never()).persistAccepted(any(), anyString(), any(), any(), any(), any());
        verify(partRepository, never()).save(any());
    }

    @Test
    void nominalStockColumnPresentButEmpty_rejectsRow() {
        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock,nominal_stock
                PN-1,2026-10-12,10,
                """);

        StockImportResultDTO result = service.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("ERROR");
        assertThat(result.getErrors()).singleElement().satisfies(err ->
                assertThat(err.getReason()).contains("nominal_stock is present but empty"));
        verify(persistenceService, never()).persistAccepted(any(), anyString(), any(), any(), any(), any());
    }

    @Test
    void nominalStockColumnAbsent_delegatesWithNominalNotPresent() {
        when(partRepository.findExistingPartNumbers(anyCollection())).thenReturn(Set.of("PN-1"));
        when(persistenceService.persistAccepted(any(), anyString(), any(), any(), any(), any()))
                .thenReturn(StockImportResultDTO.builder()
                        .status("OK")
                        .insertedCount(1)
                        .updatedCount(0)
                        .rejectedCount(0)
                        .duplicateCollapsedCount(0)
                        .importLogId(7L)
                        .warnings(java.util.List.of())
                        .errors(java.util.List.of())
                        .build());

        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock
                PN-1,2026-10-12,10
                """);

        StockImportResultDTO result = service.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("OK");
        ArgumentCaptor<StockImportService.ParseOutcome> captor =
                ArgumentCaptor.forClass(StockImportService.ParseOutcome.class);
        verify(persistenceService).persistAccepted(captor.capture(), eq("OK"), any(), eq("tester"), any(), any());
        StockImportService.AcceptedRow row = captor.getValue().accepted.values().iterator().next();
        assertThat(row.nominalStockPresent()).isFalse();
        assertThat(row.nominalStock()).isNull();
    }

    @Test
    void nominalStockValidValue_delegatesWithNominalPresent() {
        when(partRepository.findExistingPartNumbers(anyCollection())).thenReturn(Set.of("PN-1"));
        when(persistenceService.persistAccepted(any(), anyString(), any(), any(), any(), any()))
                .thenReturn(StockImportResultDTO.builder()
                        .status("OK")
                        .insertedCount(0)
                        .updatedCount(1)
                        .rejectedCount(0)
                        .duplicateCollapsedCount(0)
                        .importLogId(8L)
                        .warnings(java.util.List.of())
                        .errors(java.util.List.of())
                        .build());

        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock,nominal_stock
                PN-1,2026-10-12,10,100.5
                """);

        service.importCsv(file, "tester", null);

        ArgumentCaptor<StockImportService.ParseOutcome> captor =
                ArgumentCaptor.forClass(StockImportService.ParseOutcome.class);
        verify(persistenceService).persistAccepted(captor.capture(), eq("OK"), any(), eq("tester"), any(), any());
        StockImportService.AcceptedRow row = captor.getValue().accepted.values().iterator().next();
        assertThat(row.nominalStockPresent()).isTrue();
        assertThat(row.nominalStock()).isEqualByComparingTo("100.5");
    }

    @Test
    void intraFileDuplicate_keepsLastRow_withWarning() {
        when(partRepository.findExistingPartNumbers(anyCollection())).thenReturn(Set.of("PN-1"));
        when(persistenceService.persistAccepted(any(), anyString(), any(), any(), any(), any()))
                .thenAnswer(invocation -> {
                    StockImportService.ParseOutcome parsed = invocation.getArgument(0);
                    return StockImportResultDTO.builder()
                            .status("OK")
                            .insertedCount(1)
                            .updatedCount(0)
                            .rejectedCount(0)
                            .duplicateCollapsedCount(parsed.duplicateCollapsedCount)
                            .importLogId(1L)
                            .warnings(parsed.warnings)
                            .errors(parsed.errors)
                            .build();
                });

        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock,warehouse_code
                PN-1,2026-10-12,10,120
                PN-1,2026-10-12,99,120
                """);

        StockImportResultDTO result = service.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("OK");
        assertThat(result.getDuplicateCollapsedCount()).isEqualTo(1);
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("Duplicate key"));

        ArgumentCaptor<StockImportService.ParseOutcome> captor =
                ArgumentCaptor.forClass(StockImportService.ParseOutcome.class);
        verify(persistenceService).persistAccepted(captor.capture(), eq("OK"), any(), eq("tester"), any(), any());
        assertThat(captor.getValue().accepted.values().iterator().next().currentStock())
                .isEqualByComparingTo("99");
    }

    @Test
    void partialImport_delegatesOnlyValidRows() {
        when(partRepository.findExistingPartNumbers(anyCollection())).thenReturn(Set.of("PN-OK"));
        when(persistenceService.persistAccepted(any(), anyString(), any(), any(), any(), any()))
                .thenReturn(StockImportResultDTO.builder()
                        .status("PARTIAL")
                        .insertedCount(1)
                        .updatedCount(0)
                        .rejectedCount(2)
                        .duplicateCollapsedCount(0)
                        .importLogId(42L)
                        .warnings(java.util.List.of())
                        .errors(java.util.List.of())
                        .build());

        MockMultipartFile file = csv("""
                part_number;snapshot_date;current_stock
                PN-OK;2026-10-12;3
                PN-BAD;2026-10-12;4
                PN-NEG;2026-10-12;-1
                """);

        StockImportResultDTO result = service.importCsv(file, "tester", null);

        assertThat(result.getStatus()).isEqualTo("PARTIAL");
        verify(persistenceService).persistAccepted(any(), eq("PARTIAL"), any(), eq("tester"), any(), any());
    }

    @Test
    void persistenceFailure_recordsFailureAudit_andRethrows_neverSuccess() {
        when(partRepository.findExistingPartNumbers(anyCollection())).thenReturn(Set.of("PN-1"));
        when(persistenceService.persistAccepted(any(), anyString(), any(), any(), any(), any()))
                .thenThrow(new DataIntegrityViolationException("constraint"));

        MockMultipartFile file = csv("""
                part_number,snapshot_date,current_stock
                PN-1,2026-10-12,10
                """);

        assertThatThrownBy(() -> service.importCsv(file, "tester", null))
                .isInstanceOf(DataIntegrityViolationException.class);

        verify(auditService).record(
                eq("STOCK"),
                any(),
                eq(0),
                eq("tester"),
                eq("ERROR"),
                eq("Stock CSV import failed during persistence; all snapshot changes were rolled back"));
    }

    @Test
    void oversizedFile_throwsBadRequest() {
        byte[] payload = new byte[(int) StockImportService.MAX_FILE_BYTES + 1];
        MockMultipartFile file = new MockMultipartFile(
                "file", "big.csv", "text/csv", payload);

        assertThatThrownBy(() -> service.importCsv(file, null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("5 MB");
        verify(persistenceService, never()).persistAccepted(any(), anyString(), any(), any(), any(), any());
    }

    private static MockMultipartFile csv(String content) {
        return new MockMultipartFile(
                "file",
                "stock.csv",
                "text/csv",
                content.getBytes(StandardCharsets.UTF_8));
    }
}
