/**
 * The API speaks dd.MM.yyyy; HTML date inputs speak yyyy-MM-dd. These swap the
 * field order and nothing else: no validation, and undefined stays undefined,
 * so each call site keeps its own fallback.
 */
export const toWireDate = (iso?: string): string | undefined => iso?.split("-").reverse().join(".");

export const fromWireDate = (wire?: string): string | undefined =>
  wire?.split(".").reverse().join("-");
