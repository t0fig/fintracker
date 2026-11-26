export const addTag = (tags: string[], draft: string, allowed?: string[]): string[] => {
  const typed = draft.trim().toLowerCase();
  const tag = allowed ? allowed.find((known) => known.toLowerCase() === typed) : typed;
  if (!tag || tags.some((existing) => existing.toLowerCase() === tag.toLowerCase())) {
    return tags;
  }
  return [...tags, tag];
};
