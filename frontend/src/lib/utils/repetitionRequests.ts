import { get, post, put, remove } from "#lib/utils/requestHelpers.ts";
import type { Repetition } from "#lib/api.ts";

export const getRepetitions = async (
  query: string,
  access_token: string
): Promise<Repetition[]> => {
  return await get("/repetitions?" + query, access_token).then((res) => res.json());
};

export const getRepetition = async (id: string, access_token: string): Promise<Repetition> => {
  const res = await get(`/repetitions/${id}`, access_token);
  if (!res.ok) throw new Error(`Repetition ${id} could not be loaded: ${res.status}`);
  return res.json();
};

export const addRepetition = async (repetition: Repetition, access_token: string) => {
  return await post(`/repetitions`, repetition, access_token);
};

export const modifyRepetition = async (
  id: string,
  repetition: Repetition,
  access_token: string
) => {
  return await put(`/repetitions/${id}`, repetition, access_token);
};

export const removeRepetition = async (id: string, access_token: string) => {
  return await remove(`/repetitions/${id}`, access_token);
};
