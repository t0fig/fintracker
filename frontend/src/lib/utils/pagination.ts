export const pageCount = (total: number, size: number): number =>
  Math.max(1, Math.ceil(Math.max(0, total) / Math.max(1, size)));

export const clampPage = (page: number, total: number, size: number): number =>
  Math.min(Math.max(0, page), pageCount(total, size) - 1);

export const pageSlice = <T>(items: T[], page: number, size: number): T[] => {
  const start = clampPage(page, items.length, size) * size;
  return items.slice(start, start + size);
};
