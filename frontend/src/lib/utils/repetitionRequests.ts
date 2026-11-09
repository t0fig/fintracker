import { get, post, put, remove } from "$lib/utils/requestHelpers";
import type { Repetition } from "$lib/api";

export let getRepetitions = async (query: String, access_token: String): Promise<Repetition[]> => {
  return await get("/repetitions?" + query, access_token).then((res) => res.json());
};

export let getRepetition = async (id: String, access_token: String): Promise<Repetition> => {
  return await get(`/repetitions/${id}`, access_token).then((res) => res.json());
};

export let addRepetition = async (repetition: Repetition, access_token: String) => {
  return await post(`/repetitions`, repetition, access_token);
};

export let modifyRepetition = async (id: String, repetition: Repetition, access_token: String) => {
  return await put(`/repetitions/${id}`, repetition, access_token);
};

export let removeRepetition = async (id: String, access_token: String) => {
  return await remove(`/repetitions/${id}`, access_token);
};
