package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.StockSnapshotDTO;
import com.sebn.dashboard.entity.SebnPart;
import com.sebn.dashboard.entity.SebnStockSnapshot;
import com.sebn.dashboard.repository.SebnPartRepository;
import com.sebn.dashboard.repository.SebnStockSnapshotRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StockSnapshotServiceTest {

    @Mock
    SebnStockSnapshotRepository stockSnapshotRepository;

    @Mock
    SebnPartRepository partRepository;

    @InjectMocks
    StockSnapshotService stockSnapshotService;

    @Test
    void getSnapshots_returnsMappedDtos() {
        SebnStockSnapshot snapshot = new SebnStockSnapshot();
        snapshot.setId(1L);
        snapshot.setPartNumber("PN-1");
        snapshot.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot.setWarehouseCode("WH1");
        snapshot.setCurrentStock(new BigDecimal("100.5"));
        snapshot.setNominalStock(new BigDecimal("150.0"));
        snapshot.setSource("FILE_IMPORT");
        snapshot.setImportedAt(LocalDateTime.now());

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("Test Part");

        when(stockSnapshotRepository.findByFilters(null, null, null))
                .thenReturn(List.of(snapshot));
        when(partRepository.findAllById(anyList()))
                .thenReturn(List.of(part));

        List<StockSnapshotDTO> result = stockSnapshotService.getSnapshots(null, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getPartNumber()).isEqualTo("PN-1");
        assertThat(result.get(0).getPartDescription()).isEqualTo("Test Part");
        assertThat(result.get(0).getCurrentStock()).isEqualByComparingTo("100.5");
        assertThat(result.get(0).getNominalStock()).isEqualByComparingTo("150.0");
    }

    @Test
    void getSnapshots_withFilters_callsRepositoryWithFilters() {
        when(stockSnapshotRepository.findByFilters("PN-1", LocalDate.of(2026, 10, 12), "WH1"))
                .thenReturn(List.of());
        when(partRepository.findAllById(anyList()))
                .thenReturn(List.of());

        stockSnapshotService.getSnapshots("PN-1", LocalDate.of(2026, 10, 12), "WH1");

        // Verify repository was called with correct filters
        // (implicit verification through the mock returning empty list)
    }

    @Test
    void getSnapshots_withNullNominalStock_mapsCorrectly() {
        SebnStockSnapshot snapshot = new SebnStockSnapshot();
        snapshot.setId(1L);
        snapshot.setPartNumber("PN-1");
        snapshot.setSnapshotDate(LocalDate.of(2026, 10, 12));
        snapshot.setWarehouseCode("");
        snapshot.setCurrentStock(new BigDecimal("100"));
        snapshot.setNominalStock(null);
        snapshot.setSource("MANUAL");
        snapshot.setImportedAt(LocalDateTime.now());

        SebnPart part = new SebnPart();
        part.setPartNumber("PN-1");
        part.setDescription("");

        when(stockSnapshotRepository.findByFilters(null, null, null))
                .thenReturn(List.of(snapshot));
        when(partRepository.findAllById(anyList()))
                .thenReturn(List.of(part));

        List<StockSnapshotDTO> result = stockSnapshotService.getSnapshots(null, null, null);

        assertThat(result.get(0).getNominalStock()).isNull();
    }
}
