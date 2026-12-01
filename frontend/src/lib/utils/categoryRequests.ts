import { readJson } from "#lib/utils/apiError.ts";
import { get, post, put, remove } from "#lib/utils/requestHelpers.ts";
import type { Category, CategoryRequest } from "#lib/api.ts";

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

export const reorderCategories = (ids: number[], accessToken: string) =>
  put("/categories/order", { ids }, accessToken);
