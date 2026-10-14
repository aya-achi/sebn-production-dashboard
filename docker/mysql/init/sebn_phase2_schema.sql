-- ============================================================
-- SEBN Production Intelligence — Phase 2, Step 1
-- File: sebn_phase2_schema.sql
--
-- Creates:
--   sebn_parts       Part catalog derived from WAO WATENR values
--   sebn_import_log  Data-import provenance audit trail
--
-- Safety guarantees:
--   * Uses CREATE TABLE IF NOT EXISTS — safe to rerun on any
--     deployment including one where the tables already exist.
--   * INSERT INTO sebn_parts uses INSERT IGNORE — existing catalog
--     rows are never overwritten on subsequent runs.
--   * wao_orders is never modified: no UPDATE, DELETE, DROP or
--     ALTER touches that table.
--   * Designed for MySQL 8.0, utf8mb4, InnoDB.
--
-- Execution order:
--   MySQL's docker-entrypoint-initdb.d runs *.sql files in
--   alphabetical order. This file is named sebn_phase2_schema.sql
--   so it executes after sebn_dashboard.sql (which creates
--   wao_orders).  On a fresh volume both files run automatically.
--   On an existing deployment apply this file manually:
--       mysql -u root -p sebn_dashboard < sebn_phase2_schema.sql
-- ============================================================

-- Set safe session defaults for this script only
SET NAMES utf8mb4;
SET time_zone = '+00:00';


-- ============================================================
-- Table: sebn_parts
--
-- Master catalog of part numbers that appear in wao_orders.
-- Populated from DISTINCT non-null, non-empty WATENR values.
-- part_number is the natural primary key and matches WATENR
-- exactly (no transformation, same length/charset).
--
-- description is derived from WABEZ1 (trimmed) where available.
-- WABEZ1 contains human-readable SAP descriptions such as
-- 'Klip RT/GE  4041..GESW'.  Rows with blank WABEZ1 receive
-- a NULL description — never an invented value.
--
-- family is reserved for future manual classification and is
-- always NULL at import time.
-- ============================================================
CREATE TABLE IF NOT EXISTS sebn_parts (
    part_number     VARCHAR(60)  NOT NULL
        COMMENT 'WAO WATENR value — exact match, no transformation',
    description     VARCHAR(255) DEFAULT NULL
        COMMENT 'Trimmed WABEZ1 from the most recent WAO row for this PN',
    family          VARCHAR(60)  DEFAULT NULL
        COMMENT 'Product family — populated manually, not from WAO',
    unit_of_measure VARCHAR(10)  DEFAULT NULL
        COMMENT 'Unit of measure — populated manually',
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
                                          ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (part_number)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Part catalog derived from WAO WATENR values. Read-only relative to WAO.';


-- ============================================================
-- Populate sebn_parts from wao_orders.
--
-- Logic:
--   1. SELECT DISTINCT WATENR — eliminates exact duplicates.
--   2. WHERE WATENR IS NOT NULL AND WATENR <> ''
--         — excludes blank or null part numbers.
--   3. TRIM(WABEZ1) — removes SAP whitespace padding from the
--         description field.  NULL when WABEZ1 is null/blank.
--   4. Subquery uses MAX(id) to select one canonical row per PN
--         so description comes from a deterministic source.
--   5. INSERT IGNORE — if a row for this part_number already
--         exists, it is silently skipped.  Existing catalog
--         entries are never overwritten.
-- ============================================================
INSERT IGNORE INTO sebn_parts (part_number, description)
SELECT
    w.WATENR                                                    AS part_number,
    NULLIF(TRIM(w.WABEZ1), '')                                  AS description
FROM wao_orders w
INNER JOIN (
    -- Pick one canonical row per WATENR (the row with the highest id)
    -- so description is deterministic without requiring ORDER BY in INSERT
    SELECT WATENR, MAX(id) AS max_id
    FROM wao_orders
    WHERE WATENR IS NOT NULL
      AND WATENR <> ''
    GROUP BY WATENR
) AS canonical ON w.id = canonical.max_id;


-- ============================================================
-- Table: sebn_import_log
--
-- Tracks every data import operation (stock, demand, capacity,
-- WAO re-imports) for audit and provenance purposes.
-- This table contains only metadata — no actual data records.
--
-- import_type:  STOCK | DEMAND | CAPACITY | WAO | OTHER
-- status:       OK | ERROR | PARTIAL
-- ============================================================
CREATE TABLE IF NOT EXISTS sebn_import_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    import_type   VARCHAR(30)  NOT NULL
        COMMENT 'Category: STOCK, DEMAND, CAPACITY, WAO, OTHER',
    source_file   VARCHAR(255) DEFAULT NULL
        COMMENT 'Original filename or URI if applicable',
    record_count  INT          DEFAULT NULL
        COMMENT 'Number of rows imported or attempted',
    imported_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    imported_by   VARCHAR(50)  DEFAULT NULL
        COMMENT 'User or process that triggered the import',
    status        VARCHAR(20)  NOT NULL DEFAULT 'OK'
        COMMENT 'OK | ERROR | PARTIAL',
    message       TEXT         DEFAULT NULL
        COMMENT 'Error message or summary notes',
    PRIMARY KEY (id),
    -- Index for queries filtered by type + date (dashboard freshness panel)
    KEY ix_log_type_date (import_type, imported_at)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Audit trail for all data import operations.';


-- ============================================================
-- Log this schema migration itself so provenance is tracked
-- from the very first run.  INSERT IGNORE prevents a duplicate
-- entry on subsequent runs of this script.
-- ============================================================
INSERT IGNORE INTO sebn_import_log (id, import_type, source_file, status, message)
VALUES (
    1,
    'SCHEMA',
    'sebn_phase2_schema.sql',
    'OK',
    'Phase 2 Step 1: created sebn_parts and sebn_import_log tables.'
);
