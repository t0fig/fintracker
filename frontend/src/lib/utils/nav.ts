export const navCurrent = (path: string, href: string): "page" | "true" | undefined => {
  const target = new URL(href, `http://app${path}`).pathname;
  if (path === target) return "page";
  return target !== "/" && path.startsWith(`${target}/`) ? "true" : undefined;
};
