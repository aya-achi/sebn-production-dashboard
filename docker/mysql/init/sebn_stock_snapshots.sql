-- ============================================================
-- SEBN Production Intelligence — Phase 2, Step 2A
-- File: sebn_stock_snapshots.sql
--
-- Creates:
--   sebn_stock_snapshots   Point-in-time warehouse stock per part
--
-- Safety guarantees:
--   * CREATE TABLE IF NOT EXISTS — safe to rerun on any deployment.
--   * wao_orders, sebn_parts and sebn_import_log are never modified.
--   * No stock data is inserted here; this is schema-only.
--   * Designed for MySQL 8.0, utf8mb4, InnoDB.
--
-- Design note — NULL and UNIQUE constraints:
--   MySQL 8 standard UNIQUE indexes treat every NULL value as
--   distinct, which would allow unlimited duplicate rows when
--   warehouse_code is NULL.  To preserve a single enforceable
--   uniqueness constraint across all rows, warehouse_code is
--   declared NOT NULL with DEFAULT '' (empty string = "no
--   specific warehouse").  This follows the SAP/WAO convention
--   already used in wao_orders (empty string for absent values).
--   A single UNIQUE KEY (part_number, snapshot_date,
--   warehouse_code) then reliably prevents duplicate snapshots.
--
-- Execution order:
--   MySQL's docker-entrypoint-initdb.d executes *.sql files
--   alphabetically:
--     1. sebn_dashboard.sql          (creates wao_orders)
--     2. sebn_phase2_schema.sql      (creates sebn_parts,
--                                    sebn_import_log)
--     3. sebn_stock_snapshots.sql    (this file)
--   On an existing deployment apply manually:
--     mysql -u root -p sebn_dashboard < sebn_stock_snapshots.sql
-- ============================================================

SET NAMES utf8mb4;
SET time_zone = '+00:00';


-- ============================================================
-- Table: sebn_stock_snapshots
--
-- Stores point-in-time warehouse inventory per part number.
-- Intended for periodic manual entry or file import — NOT
-- derived from wao_orders (WAO does not carry stock levels).
--
-- Columns:
--   id              Surrogate PK, auto-incremented.
--   part_number     Matches WATENR in wao_orders / sebn_parts
--                   (no enforced FK — see rationale in
--                   sebn_phase2_schema.sql).
--   snapshot_date   The calendar date this stock level was
--                   recorded.  Stored as DATE, not DATETIME,
--                   because stock levels are day-granular.
--   warehouse_code  SAP warehouse identifier (e.g. '120').
--                   NOT NULL DEFAULT '' — empty string means
--                   "no specific warehouse" (see design note
--                   above). Matches WARMAG field convention.
--   current_stock   Measured stock quantity at snapshot_date.
--                   DECIMAL(12,2) matches wao_orders quantity
--                   precision. NOT NULL; use 0 for confirmed
--                   zero stock, never NULL.
--   nominal_stock   Target/safety-stock level for this part at
--                   this warehouse.  NULL = not yet defined.
--   source          Provenance label: MANUAL, FILE_IMPORT,
--                   DEMO.  NOT NULL.
--   imported_at     Server timestamp when this row was written.
--
-- Constraints:
--   UNIQUE (part_number, snapshot_date, warehouse_code)
--     Prevents duplicate snapshots for the same part/date/wh.
--   CHECK (current_stock >= 0)
--     Negative stock indicates a data error.
--   CHECK (nominal_stock IS NULL OR nominal_stock >= 0)
--     Nominal stock is optional but must be non-negative.
-- ============================================================
CREATE TABLE IF NOT EXISTS sebn_stock_snapshots (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    part_number     VARCHAR(60)   NOT NULL
        COMMENT 'Matches WATENR in wao_orders — no FK enforced',
    snapshot_date   DATE          NOT NULL
        COMMENT 'Calendar date this stock level was recorded',
    warehouse_code  VARCHAR(30)   NOT NULL DEFAULT ''
        COMMENT 'SAP warehouse code. Empty string = no specific warehouse.',
    current_stock   DECIMAL(12,2) NOT NULL
        COMMENT 'Stock quantity at snapshot_date. 0 = confirmed zero.',
    nominal_stock   DECIMAL(12,2) DEFAULT NULL
        COMMENT 'Target/safety-stock level. NULL = not yet defined.',
    source          VARCHAR(50)   NOT NULL DEFAULT 'MANUAL'
        COMMENT 'MANUAL | FILE_IMPORT | DEMO',
    imported_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP
        COMMENT 'Server timestamp when this row was written',

    PRIMARY KEY (id),

    -- Prevents duplicate snapshots for the same part / date / warehouse.
    -- Reliable because warehouse_code is NOT NULL (no NULL-uniqueness issue).
    UNIQUE KEY uq_stock_snapshot (part_number, snapshot_date, warehouse_code),

    -- Query patterns: fetch latest snapshot per part, or all snapshots
    -- within a date range — both served by this index.
    KEY ix_stock_part_date (part_number, snapshot_date),

    CONSTRAINT chk_current_stock_nonneg
        CHECK (current_stock >= 0),

    CONSTRAINT chk_nominal_stock_nonneg
        CHECK (nominal_stock IS NULL OR nominal_stock >= 0)

) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Point-in-time warehouse stock snapshots per part number.';


-- ============================================================
-- Record this migration in sebn_import_log for provenance.
-- INSERT IGNORE prevents a duplicate if the script is rerun.
-- id=2 follows the id=1 row written by sebn_phase2_schema.sql.
-- ============================================================
INSERT IGNORE INTO sebn_import_log (id, import_type, source_file, status, message)
VALUES (
    2,
    'SCHEMA',
    'sebn_stock_snapshots.sql',
    'OK',
    'Phase 2 Step 2A: created sebn_stock_snapshots table (schema only, no stock data).'
);
