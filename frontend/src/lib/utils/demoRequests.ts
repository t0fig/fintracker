import { ApiError, readJson } from "#lib/utils/apiError.ts";
import { post, put, remove } from "#lib/utils/requestHelpers.ts";

export type DemoLease = { username: string; expires_at: string };

export const claimSeat = async (brokerToken: string): Promise<DemoLease | null> => {
  const res = await post("/demo/leases", undefined, brokerToken);
  if (res.status === 503) return null;
  return readJson<DemoLease>(res);
};

export const releaseSeat = (username: string, brokerToken: string) =>
  remove(`/demo/leases/${encodeURIComponent(username)}`, brokerToken);

export const startDemoSession = async (timeZone: string, accessToken: string) => {
  const res = await put("/demo/session", { time_zone: timeZone }, accessToken);
  if (!res.ok) throw new ApiError(res.status, "The demo could not be prepared.");
};

export const endDemoSession = (accessToken: string) => remove("/demo/session", accessToken);
