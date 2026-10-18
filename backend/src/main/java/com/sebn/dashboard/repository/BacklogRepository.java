package com.sebn.dashboard.repository;

import com.sebn.dashboard.entity.WaoOrder;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Native SQL queries for backlog aging and critical orders.
 *
 * <p>All aggregations are performed in MySQL — no order rows are loaded into
 * Java memory. The reference date parameter is always the latest valid WARMDA
 * from the dataset (never the server clock).
 *
 * <p>The WHERE clauses mirror {@link com.sebn.dashboard.repository.WaoOrderSpecifications}:
 * {@code WAENTE} for date range, {@code WASTAT} for status, {@code WATENR} for
 * part number (LIKE). The optional time filter is intentionally omitted here
 * because WASTTE/backlog are independent of the reporting time of day.
 */
@Repository
public interface BacklogRepository extends JpaRepository<WaoOrder, Integer> {

    // ── Backlog Aging ────────────────────────────────────────────────────────

    /**
     * Count and backlog for orders whose planned end date (WASTTE) is on or after
     * the reference date (not yet overdue). Only orders with backlog {@literal >} 0.
     */
    @Query(value = """
            SELECT COUNT(*) AS orderCount,
                   COALESCE(SUM(GREATEST(0, WAURMG - WAGFMG)), 0) AS backlogQuantity
            FROM wao_orders
            WHERE GREATEST(0, WAURMG - WAGFMG) > 0
              AND WASTTE IS NOT NULL AND WASTTE <> '' AND WASTTE <> '0'
              AND WASTTE REGEXP '^[0-9]{8}$'
              AND WASTTE >= :referenceDate
              AND (:startDate IS NULL OR WAENTE >= :startDate)
              AND (:endDate   IS NULL OR WAENTE <= :endDate)
              AND (:status    IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            """, nativeQuery = true)
    List<Object[]> countNotDue(
            @Param("referenceDate") String referenceDate,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber);

    /**
     * Count and backlog for orders overdue by 1 to 3 days (WASTTE is 1–3 days before referenceDate).
     * Uses TO_DAYS() which works reliably with YYYYMMDD strings in MySQL.
     */
    @Query(value = """
            SELECT COUNT(*) AS orderCount,
                   COALESCE(SUM(GREATEST(0, WAURMG - WAGFMG)), 0) AS backlogQuantity
            FROM wao_orders
            WHERE GREATEST(0, WAURMG - WAGFMG) > 0
              AND WASTTE IS NOT NULL AND WASTTE <> '' AND WASTTE <> '0'
              AND WASTTE REGEXP '^[0-9]{8}$'
              AND (TO_DAYS(STR_TO_DATE(:referenceDate,'%Y%m%d'))
                   - TO_DAYS(STR_TO_DATE(WASTTE,'%Y%m%d'))) BETWEEN 1 AND 3
              AND (:startDate IS NULL OR WAENTE >= :startDate)
              AND (:endDate   IS NULL OR WAENTE <= :endDate)
              AND (:status    IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            """, nativeQuery = true)
    List<Object[]> countOverdue1To3(
            @Param("referenceDate") String referenceDate,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber);

    /**
     * Count and backlog for orders overdue by 4 to 7 days.
     */
    @Query(value = """
            SELECT COUNT(*) AS orderCount,
                   COALESCE(SUM(GREATEST(0, WAURMG - WAGFMG)), 0) AS backlogQuantity
            FROM wao_orders
            WHERE GREATEST(0, WAURMG - WAGFMG) > 0
              AND WASTTE IS NOT NULL AND WASTTE <> '' AND WASTTE <> '0'
              AND WASTTE REGEXP '^[0-9]{8}$'
              AND (TO_DAYS(STR_TO_DATE(:referenceDate,'%Y%m%d'))
                   - TO_DAYS(STR_TO_DATE(WASTTE,'%Y%m%d'))) BETWEEN 4 AND 7
              AND (:startDate IS NULL OR WAENTE >= :startDate)
              AND (:endDate   IS NULL OR WAENTE <= :endDate)
              AND (:status    IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            """, nativeQuery = true)
    List<Object[]> countOverdue4To7(
            @Param("referenceDate") String referenceDate,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber);

    /**
     * Count and backlog for orders overdue by more than 7 days.
     */
    @Query(value = """
            SELECT COUNT(*) AS orderCount,
                   COALESCE(SUM(GREATEST(0, WAURMG - WAGFMG)), 0) AS backlogQuantity
            FROM wao_orders
            WHERE GREATEST(0, WAURMG - WAGFMG) > 0
              AND WASTTE IS NOT NULL AND WASTTE <> '' AND WASTTE <> '0'
              AND WASTTE REGEXP '^[0-9]{8}$'
              AND (TO_DAYS(STR_TO_DATE(:referenceDate,'%Y%m%d'))
                   - TO_DAYS(STR_TO_DATE(WASTTE,'%Y%m%d'))) > 7
              AND (:startDate IS NULL OR WAENTE >= :startDate)
              AND (:endDate   IS NULL OR WAENTE <= :endDate)
              AND (:status    IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            """, nativeQuery = true)
    List<Object[]> countOverdueMoreThan7(
            @Param("referenceDate") String referenceDate,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber);

    /**
     * Count and backlog for orders whose planned end date is missing or invalid.
     */
    @Query(value = """
            SELECT COUNT(*) AS orderCount,
                   COALESCE(SUM(GREATEST(0, WAURMG - WAGFMG)), 0) AS backlogQuantity
            FROM wao_orders
            WHERE GREATEST(0, WAURMG - WAGFMG) > 0
              AND (WASTTE IS NULL OR WASTTE = '' OR WASTTE = '0'
                   OR NOT (WASTTE REGEXP '^[0-9]{8}$'))
              AND (:startDate IS NULL OR WAENTE >= :startDate)
              AND (:endDate   IS NULL OR WAENTE <= :endDate)
              AND (:status    IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            """, nativeQuery = true)
    List<Object[]> countUnknownDueDate(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber);

    /**
     * Total order count with backlog {@literal >} 0 in scope.
     */
    @Query(value = """
            SELECT COUNT(*)
            FROM wao_orders
            WHERE GREATEST(0, WAURMG - WAGFMG) > 0
              AND (:startDate IS NULL OR WAENTE >= :startDate)
              AND (:endDate   IS NULL OR WAENTE <= :endDate)
              AND (:status    IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            """, nativeQuery = true)
    long countTotalWithBacklog(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber);

    // ── Production Situation ─────────────────────────────────────────────────

    /** Total order count in scope (all backlog values). */
    @Query(value = """
            SELECT COUNT(*)
            FROM wao_orders
            WHERE (:startDate IS NULL OR WAENTE >= :startDate)
              AND (:endDate   IS NULL OR WAENTE <= :endDate)
              AND (:status    IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            """, nativeQuery = true)
    long countTotalOrders(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber);

    /**
     * Count of individual orders with backlog {@literal >} 0 whose WASTTE is strictly
     * before the reference date (overdue with remaining work).
     */
    @Query(value = """
            SELECT COUNT(*)
            FROM wao_orders
            WHERE GREATEST(0, WAURMG - WAGFMG) > 0
              AND WASTTE IS NOT NULL AND WASTTE <> '' AND WASTTE <> '0'
              AND WASTTE REGEXP '^[0-9]{8}$'
              AND WASTTE < :referenceDate
              AND (:startDate IS NULL OR WAENTE >= :startDate)
              AND (:endDate   IS NULL OR WAENTE <= :endDate)
              AND (:status    IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            """, nativeQuery = true)
    long countOverdueWithBacklog(
            @Param("referenceDate") String referenceDate,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber);

    /**
     * Latest valid WARMDA in the filtered scope (YYYYMMDD string).
     */
    @Query(value = """
            SELECT MAX(WARMDA)
            FROM wao_orders
            WHERE WARMDA IS NOT NULL AND WARMDA <> '' AND WARMDA <> '0'
              AND WARMDA REGEXP '^[0-9]{8}$'
              AND (:startDate IS NULL OR WAENTE >= :startDate)
              AND (:endDate   IS NULL OR WAENTE <= :endDate)
              AND (:status    IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            """, nativeQuery = true)
    String findLatestReportingDateInScope(
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber);

    // ── Backlog Pareto ────────────────────────────────────────────────────────

    /**
     * Returns the sum of positive backlog across ALL part numbers in the scope.
     * This is used as the denominator for Pareto percentage calculations.
     * Unlike findBacklogParetoRows, this query has no LIMIT and returns a single
     * aggregate value representing the global positive backlog.
     */
    @Query(value = """
            SELECT COALESCE(SUM(part_backlog), 0)
            FROM (
                SELECT
                    GREATEST(0, COALESCE(SUM(WAURMG), 0) - COALESCE(SUM(WAGFMG), 0)) AS part_backlog
                FROM wao_orders
                WHERE (:startDate  IS NULL OR WAENTE >= :startDate)
                  AND (:endDate    IS NULL OR WAENTE <= :endDate)
                  AND (:status     IS NULL OR WASTAT = :status)
                  AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
                  AND WASTAT <> '50'
                GROUP BY WATENR
                HAVING GREATEST(0, COALESCE(SUM(WAURMG), 0) - COALESCE(SUM(WAGFMG), 0)) > 0
            ) AS subquery
            """, nativeQuery = true)
    BigDecimal findGlobalPositiveBacklogSum(
            @Param("startDate")  String startDate,
            @Param("endDate")    String endDate,
            @Param("status")     String status,
            @Param("partNumber") String partNumber);

    /**
     * Returns part-number rows sorted by backlog descending with part-number
     * ascending as a stable tie-breaker.  Rows with zero or negative backlog
     * are excluded at SQL level.
     *
     * <p>Each row: WATENR, partBacklog.  Percentage and cumulative calculation
     * are performed in Java to avoid floating-point accumulation in MySQL.
     *
     * <p>The 30-row cap prevents accidental over-fetching; the caller trims to
     * the 80% threshold before returning to the client.
     */
    @Query(value = """
            SELECT
                WATENR                                                                AS partNumber,
                GREATEST(0, COALESCE(SUM(WAURMG), 0) - COALESCE(SUM(WAGFMG), 0))   AS partBacklog
            FROM wao_orders
            WHERE (:startDate  IS NULL OR WAENTE >= :startDate)
              AND (:endDate    IS NULL OR WAENTE <= :endDate)
              AND (:status     IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
              AND WASTAT <> '50'
            GROUP BY WATENR
            HAVING GREATEST(0, COALESCE(SUM(WAURMG), 0) - COALESCE(SUM(WAGFMG), 0)) > 0
            ORDER BY partBacklog DESC, WATENR ASC
            LIMIT 30
            """, nativeQuery = true)
    List<Object[]> findBacklogParetoRows(
            @Param("startDate")  String startDate,
            @Param("endDate")    String endDate,
            @Param("status")     String status,
            @Param("partNumber") String partNumber);

    /**
     * Returns the top {@code limit} orders with backlog {@literal >} 0, sorted by:
     * <ol>
     *   <li>Overdue orders first (WASTTE valid and {@literal <} referenceDate)</li>
     *   <li>daysOverdue descending (most overdue first)</li>
     *   <li>backlog descending</li>
     *   <li>WAAUNR ascending</li>
     * </ol>
     * Each row: WAAUNR, WATENR, WASTTE, WAURMG, WAGFMG, backlog, completionRate,
     * WASTAT, daysOverdue, overdue (0/1).
     */
    @Query(value = """
            SELECT
                WAAUNR                                                   AS orderNumber,
                WATENR                                                   AS partNumber,
                WASTTE                                                   AS plannedEndDate,
                WAURMG                                                   AS plannedQuantity,
                WAGFMG                                                   AS reportedQuantity,
                GREATEST(0, WAURMG - WAGFMG)                            AS backlog,
                CASE WHEN WAURMG > 0
                     THEN ROUND(WAGFMG * 100.0 / WAURMG, 2)
                     ELSE 0 END                                          AS completionRate,
                WASTAT                                                   AS status,
                CASE
                    WHEN WASTTE IS NOT NULL AND WASTTE <> '' AND WASTTE <> '0'
                         AND WASTTE REGEXP '^[0-9]{8}$'
                         AND WASTTE < :referenceDate
                    THEN (TO_DAYS(STR_TO_DATE(:referenceDate,'%Y%m%d'))
                          - TO_DAYS(STR_TO_DATE(WASTTE,'%Y%m%d')))
                    ELSE 0 END                                           AS daysOverdue,
                CASE
                    WHEN WASTTE IS NOT NULL AND WASTTE <> '' AND WASTTE <> '0'
                         AND WASTTE REGEXP '^[0-9]{8}$'
                         AND WASTTE < :referenceDate
                    THEN 1 ELSE 0 END                                   AS overdue
            FROM wao_orders
            WHERE GREATEST(0, WAURMG - WAGFMG) > 0
              AND (:startDate  IS NULL OR WAENTE >= :startDate)
              AND (:endDate    IS NULL OR WAENTE <= :endDate)
              AND (:status     IS NULL OR WASTAT = :status)
              AND (:partNumber IS NULL OR LOWER(WATENR) LIKE LOWER(CONCAT('%', :partNumber, '%')))
            ORDER BY
                overdue DESC,
                daysOverdue DESC,
                backlog DESC,
                WAAUNR ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Object[]> findCriticalOrders(
            @Param("referenceDate") String referenceDate,
            @Param("startDate") String startDate,
            @Param("endDate") String endDate,
            @Param("status") String status,
            @Param("partNumber") String partNumber,
            @Param("limit") int limit);
}
