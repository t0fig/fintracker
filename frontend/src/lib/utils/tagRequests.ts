import { get, post, remove } from "$lib/utils/requestHelpers";
import type { Tag } from "$lib/api";

export let getTags = async (access_token: String): Promise<Tag[]> => {
  return await get("/tags", access_token).then((res) => res.json());
};
export let addTag = async (name: String, access_token: String) => {
  return await post("/tags", { name: name.toLowerCase() }, access_token);
};
export let removeTag = async (id: String, access_token: String) => {
  return await remove(`/tags/${id}`, access_token);
};
