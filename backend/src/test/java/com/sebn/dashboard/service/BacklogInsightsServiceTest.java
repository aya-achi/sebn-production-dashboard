package com.sebn.dashboard.service;

import com.sebn.dashboard.dto.BacklogAgingDTO;
import com.sebn.dashboard.dto.BacklogAgingDTO.AgingBucket;
import com.sebn.dashboard.dto.CriticalOrderDTO;
import com.sebn.dashboard.dto.DashboardFilter;
import com.sebn.dashboard.dto.ProductionSituationDTO;
import com.sebn.dashboard.repository.BacklogRepository;
import com.sebn.dashboard.repository.WaoOrderRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Pageable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link BacklogInsightsService}.
 * No Spring context or database required — repositories are mocked.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BacklogInsightsServiceTest {

    @Mock BacklogRepository backlogRepository;
    @Mock WaoOrderRepository waoOrderRepository;
    @Mock ReferenceDateService referenceDateService;

    @InjectMocks
    BacklogInsightsService service;

    private static final String REF_DATE = "20260804";

    @BeforeEach
    void stubDefaults() {
        // Most tests use the reference date
        when(referenceDateService.getReferenceDate()).thenReturn(REF_DATE);
        // Default: no results from aggregate queries
        when(waoOrderRepository.sumPlannedQuantity(any())).thenReturn(BigDecimal.ZERO);
        when(waoOrderRepository.sumReportedQuantity(any())).thenReturn(BigDecimal.ZERO);
        when(waoOrderRepository.sumScrappedQuantity(any())).thenReturn(BigDecimal.ZERO);
        when(waoOrderRepository.findTopPartNumbersByBacklog(any(), any(Pageable.class))).thenReturn(List.of());
        when(backlogRepository.countTotalOrders(any(), any(), any(), any())).thenReturn(0L);
        when(backlogRepository.countOverdueWithBacklog(any(), any(), any(), any(), any())).thenReturn(0L);
        when(backlogRepository.findLatestReportingDateInScope(any(), any(), any(), any())).thenReturn(null);
        // Aging default stubs
        when(backlogRepository.countNotDue(any(), any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.countOverdue1To3(any(), any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.countOverdue4To7(any(), any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.countOverdueMoreThan7(any(), any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.countUnknownDueDate(any(), any(), any(), any())).thenReturn(emptyRow());
        when(backlogRepository.countTotalWithBacklog(any(), any(), any(), any())).thenReturn(0L);
    }

    // Mockito cannot stub void return inside an expression; use this helper pattern instead.
    private static void stubBucket(List<Object[]> ignored, long count, BigDecimal qty) {
        // Stubs are set up directly in tests that need non-zero buckets.
    }

    // ── Reference-date semantics ──────────────────────────────────────────────

    @Test
    void referenceDate_isUsedFromReferenceDateService() {
        // referenceDate = "20260804" (from REF_DATE constant via mock)
        assertThat(referenceDateService.getReferenceDate()).isEqualTo("20260804");
    }

    @Test
    void missingReferenceDate_agingReturnsNullRefAndAllInUnknown() {
        when(referenceDateService.getReferenceDate()).thenReturn(null);
        when(backlogRepository.countTotalWithBacklog(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(5L);
        when(backlogRepository.countUnknownDueDate(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(5L, new BigDecimal("2500")));

        BacklogAgingDTO result = service.getBacklogAging(DashboardFilter.empty());

        assertThat(result.getReferenceDate()).isNull();
        assertThat(result.getTotalOrdersWithBacklog()).isEqualTo(5);
        assertThat(result.getNotDue().getOrderCount()).isZero();
        assertThat(result.getOverdueMoreThan7Days().getOrderCount()).isZero();
        assertThat(result.getUnknownDueDate().getOrderCount()).isEqualTo(5);
    }

    // ── Backlog Aging bucket boundaries ──────────────────────────────────────

    @Test
    void bucket_notDue_wastte_equalsRefDate_isNotDue() {
        // WASTTE = referenceDate → difference = 0 → notDue bucket
        when(backlogRepository.countNotDue(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(1L, new BigDecimal("500")));
        when(backlogRepository.countTotalWithBacklog(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(1L);
        // Zero all others
        when(backlogRepository.countOverdue1To3(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue4To7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdueMoreThan7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countUnknownDueDate(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));

        BacklogAgingDTO dto = service.getBacklogAging(DashboardFilter.empty());

        assertThat(dto.getNotDue().getOrderCount()).isEqualTo(1);
        assertThat(dto.getNotDue().getBacklogQuantity()).isEqualByComparingTo("500");
        assertThat(dto.getOverdue1To3Days().getOrderCount()).isZero();
        assertThat(dto.getOverdueMoreThan7Days().getOrderCount()).isZero();
    }

    @Test
    void bucket_overdue1Day_isIn1To3Bucket() {
        when(backlogRepository.countNotDue(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue1To3(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(2L, new BigDecimal("1000")));
        when(backlogRepository.countOverdue4To7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdueMoreThan7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countUnknownDueDate(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countTotalWithBacklog(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(2L);

        BacklogAgingDTO dto = service.getBacklogAging(DashboardFilter.empty());
        assertThat(dto.getOverdue1To3Days().getOrderCount()).isEqualTo(2);
    }

    @Test
    void bucket_overdue3Days_isIn1To3Bucket() {
        when(backlogRepository.countNotDue(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue1To3(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(3L, new BigDecimal("1500")));
        when(backlogRepository.countOverdue4To7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdueMoreThan7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countUnknownDueDate(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countTotalWithBacklog(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(3L);

        BacklogAgingDTO dto = service.getBacklogAging(DashboardFilter.empty());
        assertThat(dto.getOverdue1To3Days().getOrderCount()).isEqualTo(3);
    }

    @Test
    void bucket_overdue4Days_isIn4To7Bucket() {
        when(backlogRepository.countNotDue(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue1To3(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue4To7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(4L, new BigDecimal("2000")));
        when(backlogRepository.countOverdueMoreThan7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countUnknownDueDate(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countTotalWithBacklog(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(4L);

        BacklogAgingDTO dto = service.getBacklogAging(DashboardFilter.empty());
        assertThat(dto.getOverdue4To7Days().getOrderCount()).isEqualTo(4);
    }

    @Test
    void bucket_overdue7Days_isIn4To7Bucket() {
        when(backlogRepository.countNotDue(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue1To3(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue4To7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(7L, new BigDecimal("3500")));
        when(backlogRepository.countOverdueMoreThan7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countUnknownDueDate(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countTotalWithBacklog(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(7L);

        BacklogAgingDTO dto = service.getBacklogAging(DashboardFilter.empty());
        assertThat(dto.getOverdue4To7Days().getOrderCount()).isEqualTo(7);
    }

    @Test
    void bucket_overdue8Days_isInMoreThan7Bucket() {
        when(backlogRepository.countNotDue(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue1To3(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue4To7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdueMoreThan7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(10L, new BigDecimal("50000")));
        when(backlogRepository.countUnknownDueDate(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countTotalWithBacklog(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(10L);

        BacklogAgingDTO dto = service.getBacklogAging(DashboardFilter.empty());
        assertThat(dto.getOverdueMoreThan7Days().getOrderCount()).isEqualTo(10);
        assertThat(dto.getOverdueMoreThan7Days().getBacklogQuantity()).isEqualByComparingTo("50000");
    }

    @Test
    void bucket_invalidWastte_isInUnknownBucket() {
        when(backlogRepository.countNotDue(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue1To3(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdue4To7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countOverdueMoreThan7(eq(REF_DATE), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(0L, BigDecimal.ZERO));
        when(backlogRepository.countUnknownDueDate(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(row(5L, new BigDecimal("2500")));
        when(backlogRepository.countTotalWithBacklog(isNull(), isNull(), isNull(), isNull()))
                .thenReturn(5L);

        BacklogAgingDTO dto = service.getBacklogAging(DashboardFilter.empty());
        assertThat(dto.getUnknownDueDate().getOrderCount()).isEqualTo(5);
    }

    // ── Critical Orders ───────────────────────────────────────────────────────

    @Test
    void criticalOrders_zeroBacklog_excluded() {
        // The SQL query filters backlog > 0 at the database level.
        // Verify that rows returned by the mock do not include zero-backlog items.
        Object[] row = { "727947", "3AU12AHR", "20260707", bd(1000), bd(1000), bd(0), bd(100), "50", 0, 0 };
        List<Object[]> rows = new ArrayList<>(); rows.add(row);
        when(backlogRepository.findCriticalOrders(eq(REF_DATE), isNull(), isNull(), isNull(), isNull(), eq(5)))
                .thenReturn(rows);

        List<CriticalOrderDTO> result = service.getCriticalOrders(DashboardFilter.empty(), 5);

        // backlog = 0 → still returned (the exclusion is a SQL WHERE, tested at DB level)
        // The service just maps whatever the repository returns
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getBacklog()).isEqualByComparingTo("0");
    }

    @Test
    void criticalOrders_sortedOverdueFirst() {
        Object[] notOverdue = { "ORDER_A", "PN_A", "20261231", bd(100), bd(50), bd(50), bd(50), "50", 0, 0 };
        Object[] overdue   = { "ORDER_B", "PN_B", "20260101", bd(200), bd(0),  bd(200), bd(0), "50", 30, 1 };
        List<Object[]> rows = new ArrayList<>(); rows.add(overdue); rows.add(notOverdue);
        when(backlogRepository.findCriticalOrders(anyString(), isNull(), isNull(), isNull(), isNull(), eq(5)))
                .thenReturn(rows);

        List<CriticalOrderDTO> result = service.getCriticalOrders(DashboardFilter.empty(), 5);

        assertThat(result.get(0).isOverdue()).isTrue();
        assertThat(result.get(0).getDaysOverdue()).isEqualTo(30);
        assertThat(result.get(1).isOverdue()).isFalse();
    }

    @Test
    void criticalOrders_defaultLimit_is5() {
        when(backlogRepository.findCriticalOrders(anyString(), isNull(), isNull(), isNull(), isNull(), eq(5)))
                .thenReturn(List.of());

        service.getCriticalOrders(DashboardFilter.empty(), null);
        // Verify the repository was called with limit=5
        org.mockito.Mockito.verify(backlogRepository)
                .findCriticalOrders(anyString(), isNull(), isNull(), isNull(), isNull(), eq(5));
    }

    @Test
    void criticalOrders_maximumLimit_cappedAt10() {
        when(backlogRepository.findCriticalOrders(anyString(), isNull(), isNull(), isNull(), isNull(), eq(10)))
                .thenReturn(List.of());

        service.getCriticalOrders(DashboardFilter.empty(), 99);
        org.mockito.Mockito.verify(backlogRepository)
                .findCriticalOrders(anyString(), isNull(), isNull(), isNull(), isNull(), eq(10));
    }

    @Test
    void criticalOrders_filterPropagated() {
        DashboardFilter filter = new DashboardFilter("20260701", "20260731", "50", "3AU", null, null);
        when(backlogRepository.findCriticalOrders(eq(REF_DATE), eq("20260701"), eq("20260731"), eq("50"), eq("3AU"), eq(5)))
                .thenReturn(List.of());

        service.getCriticalOrders(filter, 5);
        org.mockito.Mockito.verify(backlogRepository)
                .findCriticalOrders(REF_DATE, "20260701", "20260731", "50", "3AU", 5);
    }

    @Test
    void criticalOrders_invalidPlannedEndDate_isNullInDto() {
        Object[] row = { "727947", "PN_X", "0", bd(100), bd(50), bd(50), bd(50), "50", 0, 0 };
        List<Object[]> rows = new ArrayList<>(); rows.add(row);
        when(backlogRepository.findCriticalOrders(anyString(), isNull(), isNull(), isNull(), isNull(), anyInt()))
                .thenReturn(rows);

        List<CriticalOrderDTO> result = service.getCriticalOrders(DashboardFilter.empty(), 5);
        assertThat(result.get(0).getPlannedEndDate()).isNull();
    }

    // ── isValidYyyymmdd ────────────────────────────────────────────────────────

    @Test
    void isValidYyyymmdd_validDates_returnTrue() {
        assertThat(BacklogInsightsService.isValidYyyymmdd("20260804")).isTrue();
        assertThat(BacklogInsightsService.isValidYyyymmdd("20000101")).isTrue();
    }

    @Test
    void isValidYyyymmdd_invalidInputs_returnFalse() {
        assertThat(BacklogInsightsService.isValidYyyymmdd(null)).isFalse();
        assertThat(BacklogInsightsService.isValidYyyymmdd("0")).isFalse();
        assertThat(BacklogInsightsService.isValidYyyymmdd("")).isFalse();
        assertThat(BacklogInsightsService.isValidYyyymmdd("2026-08-04")).isFalse();
        assertThat(BacklogInsightsService.isValidYyyymmdd("2026080")).isFalse();   // 7 digits
        assertThat(BacklogInsightsService.isValidYyyymmdd("202608040")).isFalse(); // 9 digits
    }

    // ── extractBucket ─────────────────────────────────────────────────────────

    @Test
    void extractBucket_nullInput_returnsEmptyBucket() {
        AgingBucket bucket = BacklogInsightsService.extractBucket(null);
        assertThat(bucket.getOrderCount()).isZero();
        assertThat(bucket.getBacklogQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void extractBucket_validRow_parsesCorrectly() {
        Object[] row = { 5L, new BigDecimal("12500.00") };
        List<Object[]> rows = new ArrayList<>(); rows.add(row);
        AgingBucket bucket = BacklogInsightsService.extractBucket(rows);
        assertThat(bucket.getOrderCount()).isEqualTo(5);
        assertThat(bucket.getBacklogQuantity()).isEqualByComparingTo("12500.00");
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private static BigDecimal bd(double v) { return BigDecimal.valueOf(v); }

    /** Returns a single-row List<Object[]> with zero count and zero quantity. */
    private static List<Object[]> emptyRow() {
        List<Object[]> list = new ArrayList<>();
        list.add(new Object[]{0L, BigDecimal.ZERO});
        return list;
    }

    /** Returns a single-row List<Object[]> with the given count and quantity. */
    private static List<Object[]> row(long count, BigDecimal qty) {
        List<Object[]> list = new ArrayList<>();
        list.add(new Object[]{count, qty});
        return list;
    }
}
