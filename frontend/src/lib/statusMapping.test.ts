/**
 * Unit tests for statusMapping.ts
 *
 * Canonical WASTAT codes (business definition):
 *   10 = New
 *   15 = Transferred
 *   30 = In Progress
 *   50 = Completed
 */
import { describe, expect, it } from "vitest";
import { fromApiStatus, getStatusLabel, STATUS_LABELS, toApiStatus } from "./statusMapping";
import type { OrderStatus } from "@/types/order";

// ── fromApiStatus ─────────────────────────────────────────────────────────────

describe("fromApiStatus", () => {
  it('maps "10" to NEW', () => {
    expect(fromApiStatus("10")).toBe("NEW");
  });

  it('maps "15" to TRANSFERRED', () => {
    expect(fromApiStatus("15")).toBe("TRANSFERRED");
  });

  it('maps "30" to IN_PROGRESS', () => {
    expect(fromApiStatus("30")).toBe("IN_PROGRESS");
  });

  it('maps "50" to COMPLETED', () => {
    expect(fromApiStatus("50")).toBe("COMPLETED");
  });

  it("returns UNKNOWN for an unrecognised code", () => {
    expect(fromApiStatus("40")).toBe("UNKNOWN");
    expect(fromApiStatus("70")).toBe("UNKNOWN");
    expect(fromApiStatus("")).toBe("UNKNOWN");
    expect(fromApiStatus("99")).toBe("UNKNOWN");
  });

  it("never returns TRANSFERRED for an unknown code", () => {
    // Regression: old implementation used `?? "TRANSFERRED"` as fallback
    expect(fromApiStatus("99")).not.toBe("TRANSFERRED");
    expect(fromApiStatus("0")).not.toBe("TRANSFERRED");
  });
});

// ── toApiStatus ───────────────────────────────────────────────────────────────

describe("toApiStatus", () => {
  it('converts NEW to "10"', () => {
    expect(toApiStatus("NEW")).toBe("10");
  });

  it('converts TRANSFERRED to "15"', () => {
    expect(toApiStatus("TRANSFERRED")).toBe("15");
  });

  it('converts IN_PROGRESS to "30"', () => {
    expect(toApiStatus("IN_PROGRESS")).toBe("30");
  });

  it('converts COMPLETED to "50"', () => {
    expect(toApiStatus("COMPLETED")).toBe("50");
  });

  it("returns undefined for ALL (no filter)", () => {
    expect(toApiStatus("ALL")).toBeUndefined();
  });

  it("returns undefined for UNKNOWN (no filter — not a real WASTAT)", () => {
    expect(toApiStatus("UNKNOWN")).toBeUndefined();
  });
});

// ── STATUS_LABELS ─────────────────────────────────────────────────────────────

describe("STATUS_LABELS", () => {
  it("has correct label for every OrderStatus", () => {
    expect(STATUS_LABELS.NEW).toBe("New");
    expect(STATUS_LABELS.TRANSFERRED).toBe("Transferred");
    expect(STATUS_LABELS.IN_PROGRESS).toBe("In Progress");
    expect(STATUS_LABELS.COMPLETED).toBe("Completed");
    expect(STATUS_LABELS.UNKNOWN).toBe("Unknown");
  });
});

// ── getStatusLabel ────────────────────────────────────────────────────────────

describe("getStatusLabel", () => {
  const cases: Array<[OrderStatus, string]> = [
    ["NEW", "New"],
    ["TRANSFERRED", "Transferred"],
    ["IN_PROGRESS", "In Progress"],
    ["COMPLETED", "Completed"],
    ["UNKNOWN", "Unknown"],
  ];

  it.each(cases)("getStatusLabel(%s) === %s", (status, expected) => {
    expect(getStatusLabel(status)).toBe(expected);
  });
});

// ── Round-trip consistency ────────────────────────────────────────────────────

describe("round-trip: fromApiStatus → toApiStatus", () => {
  const knownCodes = ["10", "15", "30", "50"] as const;

  it.each(knownCodes)('code "%s" round-trips through fromApiStatus → toApiStatus', (code) => {
    const uiStatus = fromApiStatus(code);
    expect(uiStatus).not.toBe("UNKNOWN");
    expect(toApiStatus(uiStatus)).toBe(code);
  });
});
