package com.sebn.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Import provenance audit trail. Maps to {@code sebn_import_log}.
 */
@Entity
@Table(name = "sebn_import_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SebnImportLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "import_type", nullable = false, length = 30)
    private String importType;

    @Column(name = "source_file", length = 255)
    private String sourceFile;

    @Column(name = "record_count")
    private Integer recordCount;

    @Column(name = "imported_at", nullable = false)
    private LocalDateTime importedAt;

    @Column(name = "imported_by", length = 50)
    private String importedBy;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "OK";

    @Lob
    @Column(name = "message", columnDefinition = "TEXT")
    private String message;
}
