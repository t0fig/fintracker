import { get, post, remove } from "#lib/utils/requestHelpers.ts";
import type { Tag } from "#lib/api.ts";

export const getTags = async (access_token: string): Promise<Tag[]> => {
  return await get("/tags", access_token).then((res) => res.json());
};
export const addTag = async (name: string, access_token: string) => {
  return await post("/tags", { name: name.toLowerCase() }, access_token);
};
export const removeTag = async (id: string, access_token: string) => {
  return await remove(`/tags/${id}`, access_token);
};
