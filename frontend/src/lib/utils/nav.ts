export const navCurrent = (path: string, href: string): "page" | "true" | undefined => {
  if (path === href) return "page";
  return href !== "/" && path.startsWith(`${href}/`) ? "true" : undefined;
};
