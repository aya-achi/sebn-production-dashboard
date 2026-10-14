package com.sebn.dashboard.service;

import com.sebn.dashboard.repository.DataFreshnessRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides the reference date for backlog aging and critical-order calculations.
 *
 * <p>The reference date is the latest valid WARMDA value present in the dataset
 * (i.e. the newest reporting date stored in the database). It is NEVER the
 * server's current wall-clock date. This ensures that aging buckets are stable
 * and deterministic: the same query always produces the same result until new
 * data is imported.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReferenceDateService {

    private final DataFreshnessRepository dataFreshnessRepository;

    /**
     * Returns the reference date as a YYYYMMDD string, or {@code null} when
     * no valid WARMDA exists in the current dataset.
     */
    public String getReferenceDate() {
        return dataFreshnessRepository.findLatestReportingDate();
    }
}
