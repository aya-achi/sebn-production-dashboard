package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.StockSnapshotDTO;
import com.sebn.dashboard.entity.SebnPart;
import com.sebn.dashboard.entity.SebnStockSnapshot;
import com.sebn.dashboard.repository.SebnPartRepository;
import com.sebn.dashboard.repository.SebnStockSnapshotRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StockSnapshotService {

    private final SebnStockSnapshotRepository stockSnapshotRepository;
    private final SebnPartRepository partRepository;

    public List<StockSnapshotDTO> getSnapshots(String partNumber, LocalDate snapshotDate, String warehouseCode) {
        List<SebnStockSnapshot> snapshots = stockSnapshotRepository.findByFilters(partNumber, snapshotDate, warehouseCode);

        // Fetch part descriptions for all unique part numbers
        List<String> partNumbers = snapshots.stream()
                .map(SebnStockSnapshot::getPartNumber)
                .distinct()
                .toList();

        Map<String, String> partDescriptions = partRepository.findAllById(partNumbers)
                .stream()
                .collect(Collectors.toMap(
                        SebnPart::getPartNumber,
                        part -> part.getDescription() != null ? part.getDescription() : ""));

        return snapshots.stream()
                .map(snap -> StockSnapshotDTO.builder()
                        .id(snap.getId())
                        .partNumber(snap.getPartNumber())
                        .partDescription(partDescriptions.getOrDefault(snap.getPartNumber(), ""))
                        .snapshotDate(snap.getSnapshotDate())
                        .warehouseCode(snap.getWarehouseCode())
                        .currentStock(snap.getCurrentStock())
                        .nominalStock(snap.getNominalStock())
                        .source(snap.getSource())
                        .importedAt(snap.getImportedAt())
                        .build())
                .toList();
    }
}
