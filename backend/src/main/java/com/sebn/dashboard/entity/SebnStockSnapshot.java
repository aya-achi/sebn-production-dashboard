package com.sebn.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Point-in-time warehouse stock snapshot. Maps to {@code sebn_stock_snapshots}.
 */
@Entity
@Table(
        name = "sebn_stock_snapshots",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_stock_snapshot",
                columnNames = {"part_number", "snapshot_date", "warehouse_code"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SebnStockSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "part_number", nullable = false, length = 60)
    private String partNumber;

    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;

    @Column(name = "warehouse_code", nullable = false, length = 30)
    private String warehouseCode = "";

    @Column(name = "current_stock", nullable = false, precision = 12, scale = 2)
    private BigDecimal currentStock;

    @Column(name = "nominal_stock", precision = 12, scale = 2)
    private BigDecimal nominalStock;

    @Column(name = "source", nullable = false, length = 50)
    private String source = "MANUAL";

    @Column(name = "imported_at", nullable = false)
    private LocalDateTime importedAt;
}
