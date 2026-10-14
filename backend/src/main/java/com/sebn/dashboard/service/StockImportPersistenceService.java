package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.StockImportResultDTO;
import com.sebn.dashboard.entity.SebnImportLog;
import com.sebn.dashboard.entity.SebnStockSnapshot;
import com.sebn.dashboard.repository.SebnImportLogRepository;
import com.sebn.dashboard.repository.SebnStockSnapshotRepository;
import com.sebn.dashboard.service.StockImportService.AcceptedRow;
import com.sebn.dashboard.service.StockImportService.ParseOutcome;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists accepted stock snapshot upserts and the matching success/partial
 * import-log row in a single transaction. On any SQL failure the whole unit
 * rolls back (snapshots and this success log).
 */
@Service
@RequiredArgsConstructor
public class StockImportPersistenceService {

    private final SebnStockSnapshotRepository stockSnapshotRepository;
    private final SebnImportLogRepository importLogRepository;

    @Transactional
    public StockImportResultDTO persistAccepted(
            ParseOutcome parsed,
            String status,
            String sourceFile,
            String importedBy,
            String source,
            String coherenceWarning) {

        int inserted = 0;
        int updated = 0;
        LocalDateTime now = LocalDateTime.now();

        for (AcceptedRow row : parsed.accepted.values()) {
            var existing = stockSnapshotRepository.findByPartNumberAndSnapshotDateAndWarehouseCode(
                    row.partNumber(), row.snapshotDate(), row.warehouseCode());
            if (existing.isPresent()) {
                SebnStockSnapshot snap = existing.get();
                snap.setCurrentStock(row.currentStock());
                if (row.nominalStockPresent()) {
                    snap.setNominalStock(row.nominalStock());
                }
                snap.setSource(source);
                snap.setImportedAt(now);
                stockSnapshotRepository.save(snap);
                updated++;
            } else {
                SebnStockSnapshot snap = new SebnStockSnapshot();
                snap.setPartNumber(row.partNumber());
                snap.setSnapshotDate(row.snapshotDate());
                snap.setWarehouseCode(row.warehouseCode());
                snap.setCurrentStock(row.currentStock());
                snap.setNominalStock(row.nominalStockPresent() ? row.nominalStock() : null);
                snap.setSource(source);
                snap.setImportedAt(now);
                stockSnapshotRepository.save(snap);
                inserted++;
            }
        }

        SebnImportLog log = new SebnImportLog();
        log.setImportType(StockImportService.IMPORT_TYPE_STOCK);
        log.setSourceFile(sourceFile);
        log.setRecordCount(inserted + updated);
        log.setImportedAt(LocalDateTime.now());
        log.setImportedBy(importedBy);
        log.setStatus(status);
        log.setMessage(buildLogMessage(inserted, updated, parsed, source, coherenceWarning));
        SebnImportLog savedLog = importLogRepository.save(log);

        List<String> allWarnings = new ArrayList<>(parsed.warnings);
        if (coherenceWarning != null) {
            allWarnings.add(coherenceWarning);
        }

        return StockImportResultDTO.builder()
                .status(status)
                .insertedCount(inserted)
                .updatedCount(updated)
                .rejectedCount(parsed.errors.size())
                .duplicateCollapsedCount(parsed.duplicateCollapsedCount)
                .importLogId(savedLog.getId())
                .warnings(allWarnings)
                .errors(List.copyOf(parsed.errors))
                .build();
    }

    private static String buildLogMessage(int inserted, int updated, ParseOutcome parsed, String source, String coherenceWarning) {
        StringBuilder msg = new StringBuilder();
        msg.append(String.format(
                Locale.ROOT,
                "Stock CSV import: inserted=%d updated=%d rejected=%d duplicatesCollapsed=%d warnings=%d source=%s",
                inserted,
                updated,
                parsed.errors.size(),
                parsed.duplicateCollapsedCount,
                parsed.warnings.size(),
                source));
        if (coherenceWarning != null) {
            msg.append(" coherenceWarning=").append(coherenceWarning);
        }
        return msg.toString();
    }
}
