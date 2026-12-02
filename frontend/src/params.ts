import { defineParams } from "@sveltejs/kit/params";
import { SECTIONS } from "#lib/utils/accountPaths.ts";

function matchInteger(param: string) {
  return /^\d+$/.test(param);
}

export const params = defineParams({
  integer: (param) => (matchInteger(param) ? param : undefined),
  section: (param) => SECTIONS.find((section) => section === param)
});
