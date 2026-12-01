const FALLBACK = "Unexpected error occurred. Please try again and refresh the page if needed.";

export const parseApiError = (body: string): string => {
  try {
    const problem = JSON.parse(body);
    return typeof problem?.detail === "string" && problem.detail
      ? problem.detail.replace(/!$/, ".")
      : FALLBACK;
  } catch {
    return FALLBACK;
  }
};

export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string
  ) {
    super(message);
  }
}

export const readJson = async <T>(res: Response): Promise<T> => {
  if (!res.ok) {
    throw new ApiError(res.status, parseApiError(await res.text()));
  }
  return res.json();
};
