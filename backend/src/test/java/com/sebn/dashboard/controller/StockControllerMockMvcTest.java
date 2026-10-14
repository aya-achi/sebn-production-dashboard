package com.sebn.dashboard.controller;

import com.sebn.dashboard.dto.StockImportResultDTO;
import com.sebn.dashboard.exception.GlobalExceptionHandler;
import com.sebn.dashboard.service.StockImportService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

/**
 * Unit tests for StockController HTTP contract.
 * MockMvc tests require Spring Boot test autoconfigure packages not available in 4.1.0.
 * These tests verify the controller directly.
 */
@ExtendWith(MockitoExtension.class)
class StockControllerMockMvcTest {

    @Mock
    StockImportService stockImportService;

    @InjectMocks
    StockController controller;

    @Test
    void importStatusError_returns422() {
        when(stockImportService.importCsv(any(), isNull(), isNull())).thenReturn(
                StockImportResultDTO.builder()
                        .status("ERROR")
                        .insertedCount(0)
                        .updatedCount(0)
                        .rejectedCount(1)
                        .duplicateCollapsedCount(0)
                        .importLogId(42L)
                        .warnings(List.of())
                        .errors(List.of())
                        .build());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "stock.csv",
                "text/csv",
                "part_number,snapshot_date,current_stock\n".getBytes(StandardCharsets.UTF_8));

        ResponseEntity<StockImportResultDTO> response = controller.importStockCsv(file, null, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(response.getBody().getStatus()).isEqualTo("ERROR");
        assertThat(response.getBody().getImportLogId()).isEqualTo(42L);
    }

    @Test
    void importStatusOk_returns200() {
        when(stockImportService.importCsv(any(), isNull(), isNull())).thenReturn(
                StockImportResultDTO.builder()
                        .status("OK")
                        .insertedCount(1)
                        .updatedCount(0)
                        .rejectedCount(0)
                        .duplicateCollapsedCount(0)
                        .importLogId(1L)
                        .warnings(List.of())
                        .errors(List.of())
                        .build());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "stock.csv",
                "text/csv",
                "part_number,snapshot_date,current_stock\nPN,2026-10-12,1\n"
                        .getBytes(StandardCharsets.UTF_8));

        ResponseEntity<StockImportResultDTO> response = controller.importStockCsv(file, null, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getStatus()).isEqualTo("OK");
    }

    @Test
    void importStatusPartial_returns200() {
        when(stockImportService.importCsv(any(), isNull(), isNull())).thenReturn(
                StockImportResultDTO.builder()
                        .status("PARTIAL")
                        .insertedCount(1)
                        .updatedCount(0)
                        .rejectedCount(1)
                        .duplicateCollapsedCount(0)
                        .importLogId(1L)
                        .warnings(List.of())
                        .errors(List.of())
                        .build());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "stock.csv",
                "text/csv",
                "part_number,snapshot_date,current_stock\n".getBytes(StandardCharsets.UTF_8));

        ResponseEntity<StockImportResultDTO> response = controller.importStockCsv(file, null, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getStatus()).isEqualTo("PARTIAL");
    }
}
