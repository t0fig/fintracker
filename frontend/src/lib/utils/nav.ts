const HOME = /^(\/a\/\d+)?\/?$/;

export const navCurrent = (path: string, href: string): "page" | "true" | undefined => {
  const target = new URL(href, `http://app${path}`).pathname.replace(/(.)\/$/, "$1");
  if (path === target) return "page";
  return !HOME.test(target) && path.startsWith(`${target}/`) ? "true" : undefined;
};
