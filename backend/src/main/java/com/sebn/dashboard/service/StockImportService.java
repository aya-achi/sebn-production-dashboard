package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.StockImportResultDTO;
import com.sebn.dashboard.dto.StockImportRowErrorDTO;
import com.sebn.dashboard.entity.SebnImportLog;
import com.sebn.dashboard.exception.BadRequestException;
import com.sebn.dashboard.repository.SebnPartRepository;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Parses and validates stock CSV files, then delegates persistence.
 *
 * <p>Guarantees:
 * <ul>
 *   <li>Rejected rows are never written.</li>
 *   <li>Accepted snapshot upserts + success/partial log share one transaction
 *       ({@link StockImportPersistenceService}); SQL failure rolls them all back.</li>
 *   <li>After that rollback, a failure row is written via
 *       {@link StockImportAuditService} ({@code REQUIRES_NEW}); success is never returned.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class StockImportService {

    public static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    public static final String SOURCE_FILE_IMPORT = "FILE_IMPORT";
    public static final String IMPORT_TYPE_STOCK = "STOCK";

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final Set<String> REQUIRED_HEADERS =
            Set.of("part_number", "snapshot_date", "current_stock");
    private static final String FAILURE_LOG_MESSAGE =
            "Stock CSV import failed during persistence; all snapshot changes were rolled back";

    private final SebnPartRepository partRepository;
    private final StockImportPersistenceService persistenceService;
    private final StockImportAuditService auditService;
    private final StockSourceValidationService sourceValidationService;

    /**
     * Imports a UTF-8 CSV stock file.
     *
     * @param file The CSV file to import
     * @param importedBy Optional user identifier for audit trail
     * @param source Optional source identifier (e.g., SYNTHETIC, REAL_VERIFIED, FILE_IMPORT_VERIFIED)
     *               If not provided, uses the default configured source
     */
    public StockImportResultDTO importCsv(MultipartFile file, String importedBy, String source) {
        validateFile(file);

        ParseOutcome parsed = parseAndValidate(file);
        String status = resolveStatus(parsed.accepted.size(), parsed.errors.size());
        String sourceFile = truncate(file.getOriginalFilename(), 255);
        String by = truncate(blankToNull(importedBy), 50);

        // Validate source and check coherence with file name
        StockSourceValidationService.ValidationResult validationResult =
                sourceValidationService.validate(sourceFile, source);
        String effectiveSource = validationResult.getEffectiveSource();
        String coherenceWarning = validationResult.getCoherenceWarning();

        if (parsed.accepted.isEmpty()) {
            SebnImportLog log = auditService.record(
                    IMPORT_TYPE_STOCK,
                    sourceFile,
                    0,
                    by,
                    "ERROR",
                    buildErrorOnlyLogMessage(parsed));
            List<String> allWarnings = new ArrayList<>(parsed.warnings);
            if (coherenceWarning != null) {
                allWarnings.add(coherenceWarning);
            }
            return StockImportResultDTO.builder()
                    .status("ERROR")
                    .insertedCount(0)
                    .updatedCount(0)
                    .rejectedCount(parsed.errors.size())
                    .duplicateCollapsedCount(parsed.duplicateCollapsedCount)
                    .importLogId(log.getId())
                    .warnings(allWarnings)
                    .errors(List.copyOf(parsed.errors))
                    .build();
        }

        try {
            return persistenceService.persistAccepted(parsed, status, sourceFile, by, effectiveSource, coherenceWarning);
        } catch (RuntimeException ex) {
            auditService.record(
                    IMPORT_TYPE_STOCK,
                    sourceFile,
                    0,
                    by,
                    "ERROR",
                    FAILURE_LOG_MESSAGE);
            throw ex;
        }
    }

    void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("CSV file is required and must not be empty");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BadRequestException("CSV file exceeds maximum size of 5 MB");
        }
    }

    ParseOutcome parseAndValidate(MultipartFile file) {
        List<String> lines = readLines(file);
        if (lines.isEmpty()) {
            throw new BadRequestException("CSV file is empty");
        }

        String headerLine = stripBom(lines.get(0)).trim();
        if (headerLine.isEmpty()) {
            throw new BadRequestException("CSV header row is missing");
        }

        char separator = detectSeparator(headerLine);
        String[] headerCells = splitCsvLine(headerLine, separator);
        Map<String, Integer> headerIndex = mapHeaders(headerCells);

        for (String required : REQUIRED_HEADERS) {
            if (!headerIndex.containsKey(required)) {
                throw new BadRequestException("Missing required CSV column: " + required);
            }
        }

        boolean nominalColumnPresent = headerIndex.containsKey("nominal_stock");

        List<StockImportRowErrorDTO> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<String, AcceptedRow> provisional = new LinkedHashMap<>();
        Map<String, Integer> keyFirstLine = new LinkedHashMap<>();
        int duplicateCollapsedCount = 0;
        boolean sawNonEmptyWarehouse = false;

        for (int i = 1; i < lines.size(); i++) {
            int lineNo = i + 1;
            String raw = lines.get(i);
            if (raw == null || raw.isBlank()) {
                continue;
            }

            String[] cells = splitCsvLine(raw, separator);
            String partNumber = cell(cells, headerIndex.get("part_number"));
            String dateRaw = cell(cells, headerIndex.get("snapshot_date"));
            String stockRaw = cell(cells, headerIndex.get("current_stock"));
            String warehouseRaw = headerIndex.containsKey("warehouse_code")
                    ? cell(cells, headerIndex.get("warehouse_code"))
                    : "";

            List<String> rowProblems = new ArrayList<>();

            if (partNumber == null || partNumber.isBlank()) {
                rowProblems.add("part_number is required");
            } else if (partNumber.length() > 60) {
                rowProblems.add("part_number exceeds 60 characters");
            }

            LocalDate snapshotDate = null;
            if (dateRaw == null || dateRaw.isBlank()) {
                rowProblems.add("snapshot_date is required");
            } else {
                try {
                    snapshotDate = LocalDate.parse(dateRaw.trim(), DATE_FMT);
                } catch (DateTimeParseException ex) {
                    rowProblems.add("snapshot_date must be YYYY-MM-DD");
                }
            }

            BigDecimal currentStock = null;
            if (stockRaw == null || stockRaw.isBlank()) {
                rowProblems.add("current_stock is required");
            } else {
                try {
                    currentStock = parseDecimal(stockRaw);
                    if (currentStock.compareTo(BigDecimal.ZERO) < 0) {
                        rowProblems.add("current_stock must be >= 0");
                    }
                } catch (NumberFormatException ex) {
                    rowProblems.add("current_stock is not a valid number");
                }
            }

            String warehouseCode = warehouseRaw == null ? "" : warehouseRaw.trim();
            if (warehouseCode.length() > 30) {
                rowProblems.add("warehouse_code exceeds 30 characters");
            }
            if (!warehouseCode.isEmpty()) {
                sawNonEmptyWarehouse = true;
            }

            boolean nominalStockPresent = false;
            BigDecimal nominalStock = null;
            if (nominalColumnPresent) {
                String nominalRaw = cell(cells, headerIndex.get("nominal_stock"));
                if (nominalRaw == null || nominalRaw.isBlank()) {
                    rowProblems.add(
                            "nominal_stock is present but empty; provide a non-negative number "
                                    + "or omit the column to keep an existing value");
                } else {
                    try {
                        nominalStock = parseDecimal(nominalRaw);
                        if (nominalStock.compareTo(BigDecimal.ZERO) < 0) {
                            rowProblems.add("nominal_stock must be >= 0");
                        } else {
                            nominalStockPresent = true;
                        }
                    } catch (NumberFormatException ex) {
                        rowProblems.add("nominal_stock is not a valid number");
                    }
                }
            }

            if (!rowProblems.isEmpty()) {
                errors.add(StockImportRowErrorDTO.builder()
                        .line(lineNo)
                        .partNumber(blankToNull(partNumber))
                        .reason(String.join("; ", rowProblems))
                        .build());
                continue;
            }

            String key = upsertKey(partNumber.trim(), snapshotDate, warehouseCode);
            if (provisional.containsKey(key)) {
                duplicateCollapsedCount++;
                warnings.add(String.format(
                        Locale.ROOT,
                        "Duplicate key at line %d replaces line %d (%s)",
                        lineNo,
                        keyFirstLine.get(key),
                        key));
            }
            keyFirstLine.put(key, lineNo);
            provisional.put(
                    key,
                    new AcceptedRow(
                            partNumber.trim(),
                            snapshotDate,
                            warehouseCode,
                            currentStock,
                            nominalStockPresent,
                            nominalStock,
                            lineNo));
        }

        Set<String> candidateParts = provisional.values().stream()
                .map(AcceptedRow::partNumber)
                .collect(java.util.stream.Collectors.toSet());
        Set<String> existingParts = candidateParts.isEmpty()
                ? Set.of()
                : partRepository.findExistingPartNumbers(candidateParts);

        Map<String, AcceptedRow> accepted = new LinkedHashMap<>();
        for (Map.Entry<String, AcceptedRow> entry : provisional.entrySet()) {
            AcceptedRow row = entry.getValue();
            if (!existingParts.contains(row.partNumber())) {
                errors.add(StockImportRowErrorDTO.builder()
                        .line(row.sourceLine())
                        .partNumber(row.partNumber())
                        .reason("Unknown part_number: not found in sebn_parts")
                        .build());
            } else {
                accepted.put(entry.getKey(), row);
            }
        }

        if (sawNonEmptyWarehouse) {
            warnings.add(
                    "Warehouse codes are accepted as provided; no warehouse master is configured "
                            + "(WARMAG is not used as a stock warehouse catalog).");
        }

        return new ParseOutcome(accepted, errors, warnings, duplicateCollapsedCount);
    }

    private List<String> readLines(MultipartFile file) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            List<String> lines = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
            return lines;
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Unable to read CSV file");
        }
    }

    private static char detectSeparator(String headerLine) {
        int commas = countChar(headerLine, ',');
        int semis = countChar(headerLine, ';');
        return semis > commas ? ';' : ',';
    }

    private static int countChar(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }

    private static Map<String, Integer> mapHeaders(String[] headerCells) {
        Map<String, Integer> index = new LinkedHashMap<>();
        for (int i = 0; i < headerCells.length; i++) {
            String name = headerCells[i] == null ? "" : headerCells[i].trim().toLowerCase(Locale.ROOT);
            if (!name.isEmpty()) {
                index.put(name, i);
            }
        }
        return index;
    }

    static String[] splitCsvLine(String line, char separator) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == separator && !inQuotes) {
                cells.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        cells.add(current.toString());
        return cells.toArray(String[]::new);
    }

    private static String cell(String[] cells, Integer index) {
        if (index == null || index < 0 || index >= cells.length) {
            return null;
        }
        String value = cells[index];
        return value == null ? null : value.trim();
    }

    private static BigDecimal parseDecimal(String raw) {
        String normalized = raw.trim().replace(" ", "").replace(',', '.');
        return new BigDecimal(normalized);
    }

    private static String upsertKey(String partNumber, LocalDate date, String warehouse) {
        return partNumber + "|" + date + "|" + warehouse;
    }

    private static String resolveStatus(int accepted, int rejected) {
        if (accepted > 0 && rejected == 0) {
            return "OK";
        }
        if (accepted > 0) {
            return "PARTIAL";
        }
        return "ERROR";
    }

    private static String buildErrorOnlyLogMessage(ParseOutcome parsed) {
        return String.format(
                Locale.ROOT,
                "Stock CSV import: inserted=0 updated=0 rejected=%d duplicatesCollapsed=%d warnings=%d",
                parsed.errors.size(),
                parsed.duplicateCollapsedCount,
                parsed.warnings.size());
    }

    private static String stripBom(String s) {
        if (s != null && !s.isEmpty() && s.charAt(0) == '\uFEFF') {
            return s.substring(1);
        }
        return s;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    /**
     * @param nominalStockPresent {@code true} only when the CSV included a non-empty
     *     {@code nominal_stock} value; when {@code false}, upserts must leave the DB value unchanged.
     */
    public record AcceptedRow(
            String partNumber,
            LocalDate snapshotDate,
            String warehouseCode,
            BigDecimal currentStock,
            boolean nominalStockPresent,
            BigDecimal nominalStock,
            int sourceLine) {}

    public static final class ParseOutcome {
        final Map<String, AcceptedRow> accepted;
        final List<StockImportRowErrorDTO> errors;
        final List<String> warnings;
        final int duplicateCollapsedCount;

        ParseOutcome(
                Map<String, AcceptedRow> accepted,
                List<StockImportRowErrorDTO> errors,
                List<String> warnings,
                int duplicateCollapsedCount) {
            this.accepted = accepted;
            this.errors = errors;
            this.warnings = warnings;
            this.duplicateCollapsedCount = duplicateCollapsedCount;
        }
    }
}
