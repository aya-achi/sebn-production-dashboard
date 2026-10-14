package com.sebn.dashboard.controller;

import com.sebn.dashboard.dto.StockImportResultDTO;
import com.sebn.dashboard.dto.StockSnapshotDTO;
import com.sebn.dashboard.service.StockImportService;
import com.sebn.dashboard.service.StockSnapshotService;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * REST endpoints for stock CSV import and consultation.
 */
@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
@Validated
public class StockController {

    private static final int MAX_FILE_BYTES = 5 * 1024 * 1024; // 5 MB
    private static final String SOURCE_FILE_IMPORT = "FILE_IMPORT";
    private static final String IMPORT_TYPE_STOCK = "STOCK";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;

    private final StockImportService stockImportService;
    private final StockSnapshotService stockSnapshotService;

    /**
     * Imports stock snapshots from a UTF-8 CSV file (max 5 MB).
     *
     * @param file CSV file with required headers: part_number, snapshot_date, current_stock
     * @param importedBy optional user identifier for audit trail
     * @param source optional source identifier (e.g., SYNTHETIC, REAL_VERIFIED, FILE_IMPORT_VERIFIED)
     *               If not provided, uses the default configured source (FILE_IMPORT_UNVERIFIED)
     *               Note: REAL_VERIFIED and FILE_IMPORT_VERIFIED are reserved for future verification mechanisms
     *               and will be classified as UNKNOWN until such mechanisms are implemented.
     * @return import result with status, counts, and any errors
     */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<StockImportResultDTO> importStockCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "importedBy", required = false) String importedBy,
            @RequestParam(value = "source", required = false) String source) {

        StockImportResultDTO result = stockImportService.importCsv(file, importedBy, source);
        if ("ERROR".equals(result.getStatus())) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(result);
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Returns stock snapshots, optionally filtered by part number, snapshot date, and warehouse code.
     *
     * @param partNumber optional part number filter
     * @param snapshotDate optional snapshot date filter (YYYY-MM-DD)
     * @param warehouseCode optional warehouse code filter
     * @return list of stock snapshots with part descriptions
     */
    @GetMapping("/snapshots")
    public ResponseEntity<List<StockSnapshotDTO>> getSnapshots(
            @RequestParam(required = false) String partNumber,
            @RequestParam(required = false) String snapshotDate,
            @RequestParam(required = false) String warehouseCode) {

        LocalDate parsedDate = null;
        if (snapshotDate != null && !snapshotDate.isBlank()) {
            try {
                parsedDate = LocalDate.parse(snapshotDate, DATE_FMT);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Invalid snapshot date format. Use YYYY-MM-DD.");
            }
        }

        List<StockSnapshotDTO> snapshots = stockSnapshotService.getSnapshots(partNumber, parsedDate, warehouseCode);
        return ResponseEntity.ok(snapshots);
    }
}
