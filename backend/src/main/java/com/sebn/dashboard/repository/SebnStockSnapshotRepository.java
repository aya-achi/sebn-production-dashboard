package com.sebn.dashboard.repository;

import com.sebn.dashboard.entity.SebnStockSnapshot;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SebnStockSnapshotRepository extends JpaRepository<SebnStockSnapshot, Long> {

    Optional<SebnStockSnapshot> findByPartNumberAndSnapshotDateAndWarehouseCode(
            String partNumber, LocalDate snapshotDate, String warehouseCode);

    @Query("""
            SELECT s FROM SebnStockSnapshot s
            WHERE (:partNumber IS NULL OR s.partNumber = :partNumber)
            AND (:snapshotDate IS NULL OR s.snapshotDate = :snapshotDate)
            AND (:warehouseCode IS NULL OR s.warehouseCode = :warehouseCode)
            ORDER BY s.snapshotDate DESC, s.partNumber ASC
            """)
    List<SebnStockSnapshot> findByFilters(
            @Param("partNumber") String partNumber,
            @Param("snapshotDate") LocalDate snapshotDate,
            @Param("warehouseCode") String warehouseCode);

    /**
     * Returns the latest snapshot for each part number.
     * If multiple snapshots exist for the same part, returns the one with the latest snapshot_date.
     * No warehouse aggregation rule; assumes latest date is representative.
     */
    @Query("""
            SELECT s FROM SebnStockSnapshot s
            WHERE s.snapshotDate = (
                SELECT MAX(s2.snapshotDate) FROM SebnStockSnapshot s2 WHERE s2.partNumber = s.partNumber
            )
            ORDER BY s.partNumber ASC
            """)
    List<SebnStockSnapshot> findLatestSnapshotPerPart();
}
