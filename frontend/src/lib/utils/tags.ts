/** Adds a trimmed, lower-cased tag once; with `allowed`, only a known tag. */
export const addTag = (tags: string[], draft: string, allowed?: string[]): string[] => {
  const tag = draft.trim().toLowerCase();
  if (!tag || tags.includes(tag) || (allowed && !allowed.includes(tag))) {
    return tags;
  }
  return [...tags, tag];
};
