import { readJson } from "#lib/utils/apiError.ts";
import { get, post, remove } from "#lib/utils/requestHelpers.ts";
import type { Tag } from "#lib/api.ts";

export const getTags = async (accessToken: string): Promise<Tag[]> =>
  readJson(await get("/tags", accessToken));

export const addTag = (name: string, accessToken: string) =>
  post("/tags", { name: name.toLowerCase() }, accessToken);

export const removeTag = (id: string, accessToken: string) => remove(`/tags/${id}`, accessToken);
