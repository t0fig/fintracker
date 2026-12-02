export const SECTIONS = ["transactions", "import", "recurring", "settings"] as const;

export type Section = (typeof SECTIONS)[number];

const ACCOUNT_PATH = /^\/a\/(\d+)(?:\/([^/?#]+))?/;

export const sectionOf = (pathname: string): Section | undefined => {
  const section = ACCOUNT_PATH.exec(pathname)?.[2];
  return SECTIONS.find((name) => name === section);
};

export const switchedPath = (returnTo: string | undefined, accountId: number): string => {
  const section = returnTo ? sectionOf(returnTo) : undefined;
  return `/a/${accountId}${section ? `/${section}` : ""}`;
};

export const accountOf = (pathname: string): number | undefined => {
  const id = ACCOUNT_PATH.exec(pathname)?.[1];
  return id === undefined ? undefined : Number(id);
};

export const continuePath = (current: string, location: string): string => {
  const target = new URL(location, "http://app").pathname;
  if (target === "/") return "/";
  const next = accountOf(target);
  return next !== undefined && next !== accountOf(current) ? switchedPath(current, next) : current;
};
