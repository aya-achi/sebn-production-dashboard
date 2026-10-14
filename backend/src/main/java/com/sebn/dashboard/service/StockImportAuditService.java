package com.sebn.dashboard.service;

import com.sebn.dashboard.entity.SebnImportLog;
import com.sebn.dashboard.repository.SebnImportLogRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes {@code sebn_import_log} rows in an independent transaction so failure
 * audits survive rollback of the snapshot persistence transaction.
 *
 * <p>Columns match the live MySQL table: {@code id}, {@code import_type},
 * {@code source_file}, {@code record_count}, {@code imported_at},
 * {@code imported_by}, {@code status}, {@code message}.
 */
@Service
@RequiredArgsConstructor
public class StockImportAuditService {

    private final SebnImportLogRepository importLogRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public SebnImportLog record(
            String importType,
            String sourceFile,
            Integer recordCount,
            String importedBy,
            String status,
            String message) {

        SebnImportLog log = new SebnImportLog();
        log.setImportType(importType);
        log.setSourceFile(sourceFile);
        log.setRecordCount(recordCount);
        log.setImportedAt(LocalDateTime.now());
        log.setImportedBy(importedBy);
        log.setStatus(status);
        log.setMessage(message);
        return importLogRepository.save(log);
    }
}
