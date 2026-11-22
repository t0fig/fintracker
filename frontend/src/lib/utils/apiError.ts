const FALLBACK = "Unexpected error occurred. Please try again and refresh the page if needed.";

export const parseApiError = (body: string): string => {
  try {
    const problem = JSON.parse(body);
    return typeof problem?.detail === "string" && problem.detail ? problem.detail : FALLBACK;
  } catch {
    return FALLBACK;
  }
};
