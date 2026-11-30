import { fail } from "@sveltejs/kit";
import { failed, formValues } from "#lib/utils/actions.ts";
import { parseApiError } from "#lib/utils/apiError.ts";
import { inlineCategoryRequest } from "#lib/utils/categories.ts";
import { addCategory } from "#lib/utils/categoryRequests.ts";

const fieldFailure = (form: FormData, message: string) =>
  fail(400, { data: formValues(form), errors: [{ field: "category_id", message }] });

export const createInlineCategory = async (form: FormData, accessToken: string) => {
  const inline = inlineCategoryRequest(form);
  if (inline === undefined) return undefined;
  if ("error" in inline) return fieldFailure(form, inline.error);
  try {
    const res = await addCategory(inline.request, accessToken);
    if (!res.ok) return fieldFailure(form, parseApiError(await res.text()));
    form.set("category_id", String(await res.json()));
    return undefined;
  } catch (cause) {
    return failed(form, cause);
  }
};
