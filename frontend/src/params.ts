import { defineParams } from "@sveltejs/kit/params";
import { isMovedPath } from "#lib/utils/accountPaths.ts";

function matchInteger(param: string) {
  return /^\d+$/.test(param);
}

export const params = defineParams({
  integer: (param) => (matchInteger(param) ? param : undefined),
  moved: (param) => (isMovedPath(`/${param}`) ? param : undefined)
});
