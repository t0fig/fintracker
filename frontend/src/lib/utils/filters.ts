export const buildFilterQuery = (source: FormData): string =>
  new URLSearchParams(
    [...source]
      .filter(([key]) => key !== "encrypted" && key !== "password")
      .map(([key, value]) => [key, value.toString()])
  ).toString();

export const buildExportQuery = (source: URLSearchParams, withPassword: boolean): string => {
  const params = new URLSearchParams(source);
  if (!withPassword) {
    params.delete("encrypted");
    params.delete("password");
  }
  return params.toString();
};
