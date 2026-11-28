import { readJson } from "#lib/utils/apiError.ts";
import { get, post, put, remove } from "#lib/utils/requestHelpers.ts";
import type { Category, CategoryRequest } from "#lib/api.ts";
import type { CategoryUpdate } from "#lib/utils/categories.ts";

export const getCategories = async (accessToken: string): Promise<Category[]> =>
  readJson(await get("/categories", accessToken));

export const getCategory = async (id: string, accessToken: string): Promise<Category> =>
  readJson(await get(`/categories/${id}`, accessToken));

export const addCategory = (category: CategoryRequest, accessToken: string) =>
  post("/categories", category, accessToken);

export const modifyCategory = (
  id: string | number,
  category: CategoryRequest,
  accessToken: string
) => put(`/categories/${id}`, category, accessToken);

export const removeCategory = (id: string, accessToken: string) =>
  remove(`/categories/${id}`, accessToken);

export const applyCategoryUpdates = async (updates: CategoryUpdate[], accessToken: string) => {
  let last = new Response(null, { status: 204 });
  for (const { id, request } of updates) {
    last = await modifyCategory(id, request, accessToken);
    if (!last.ok) break;
  }
  return last;
};
