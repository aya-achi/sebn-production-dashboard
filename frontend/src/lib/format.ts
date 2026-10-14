const numberFormatter = new Intl.NumberFormat("en-US");

export const formatNumber = (value: number) => numberFormatter.format(value);

export const formatCompact = (value: number) =>
  new Intl.NumberFormat("en-US", { notation: "compact", maximumFractionDigits: 1 }).format(value);

export const formatPercent = (value: number) => `${value.toFixed(2)}%`;

/**
 * Safely formats a date string to a human-readable date such as "07 Aug 2026".
 *
 * - Accepts both YYYYMMDD (8 digits) and ISO format (YYYY-MM-DD).
 * - Returns "Date unavailable" for any null, blank, or unparseable input.
 * - Never returns "Invalid Date".
 *
 * Use this for all date display — do not call `new Date()` directly on API strings.
 */
export function formatDate(dateStr: string | null | undefined): string {
  if (!dateStr) return "Date unavailable";

  let dateToParse: string;

  // Handle YYYYMMDD format (8 digits)
  if (/^\d{8}$/.test(dateStr)) {
    dateToParse = `${dateStr.slice(0, 4)}-${dateStr.slice(4, 6)}-${dateStr.slice(6, 8)}T00:00:00`;
  }
  // Handle ISO format (YYYY-MM-DD)
  else if (/^\d{4}-\d{2}-\d{2}$/.test(dateStr)) {
    dateToParse = `${dateStr}T00:00:00`;
  } else {
    return "Date unavailable";
  }

  const d = new Date(dateToParse);
  if (isNaN(d.getTime())) return "Date unavailable";
  return d.toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric" });
}

/**
 * Formats a YYYYMMDD string for short X-axis display: "07/08".
 * Returns the raw string unchanged if not in YYYYMMDD format.
 */
export function formatAxisDate(yyyymmdd: string): string {
  if (/^\d{8}$/.test(yyyymmdd)) {
    return `${yyyymmdd.slice(4, 6)}/${yyyymmdd.slice(6, 8)}`;
  }
  return yyyymmdd;
}
