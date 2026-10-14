package com.sebn.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Part catalog row. Maps to {@code sebn_parts}. Read for existence checks during stock import.
 */
@Entity
@Table(name = "sebn_parts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SebnPart {

    @Id
    @Column(name = "part_number", nullable = false, length = 60)
    private String partNumber;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "family", length = 60)
    private String family;

    @Column(name = "unit_of_measure", length = 10)
    private String unitOfMeasure;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
