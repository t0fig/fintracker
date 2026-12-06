export const sidebar = $state({ collapsed: false, mounted: false });

export function readSidebar() {
  sidebar.collapsed = document.documentElement.classList.contains("nav-collapsed");
  sidebar.mounted = true;
}

export function toggleSidebar() {
  sidebar.collapsed = !sidebar.collapsed;
  document.documentElement.classList.toggle("nav-collapsed", sidebar.collapsed);
  localStorage.setItem("nav", sidebar.collapsed ? "collapsed" : "expanded");
}
