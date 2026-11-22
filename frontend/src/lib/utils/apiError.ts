/**
 * Pulls the human-readable message out of an API error body.
 *
 * Behaviour is preserved from the 13 inline copies it replaced, defects
 * included; see apiError.test.ts. The body is an ErrorDTO serialised as JSON.
 */
export const parseApiError = (body: string): string =>
  body.split(",")[1].split(":")[1].replace(/"/g, "");
