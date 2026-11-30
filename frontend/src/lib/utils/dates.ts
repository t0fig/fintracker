const dateFormat = new Intl.DateTimeFormat("en-US", {
  month: "short",
  day: "numeric",
  year: "numeric",
  timeZone: "UTC"
});

export const formatDate = (iso?: string): string =>
  iso ? dateFormat.format(Date.parse(`${iso}T00:00:00Z`)) : "";
