import { readJson } from "#lib/utils/apiError.ts";
import { get, post, put, remove } from "#lib/utils/requestHelpers.ts";
import type { Repetition, RepetitionRequest } from "#lib/api.ts";

export const getRepetitions = async (accessToken: string): Promise<Repetition[]> =>
  readJson(await get("/repetitions", accessToken));

export const getRepetition = async (id: string, accessToken: string): Promise<Repetition> =>
  readJson(await get(`/repetitions/${id}`, accessToken));

export const addRepetition = (repetition: RepetitionRequest, accessToken: string) =>
  post("/repetitions", repetition, accessToken);

export const modifyRepetition = (id: string, repetition: RepetitionRequest, accessToken: string) =>
  put(`/repetitions/${id}`, repetition, accessToken);

export const removeRepetition = (id: string, accessToken: string) =>
  remove(`/repetitions/${id}`, accessToken);
