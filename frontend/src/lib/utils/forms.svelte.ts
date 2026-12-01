import type { ActionResult, SubmitFunction } from "$app/forms";
import { tick } from "svelte";
import { toasts } from "#lib/utils/toasts.svelte.ts";

export const MESSAGES_ID = "form-messages";
export const NOT_SENT = "Could not save. Your changes are still here; try again.";

export const dialogForm = <T>(onDone: () => ((location: string) => void) | undefined) => {
  let failure: T | undefined = $state();
  const onResult = (result: ActionResult) => {
    const done = onDone();
    if (!done) return false;
    if (result.type === "redirect") {
      done(result.location);
      return true;
    }
    if (result.type === "failure") {
      failure = result.data as T;
      return true;
    }
    return false;
  };
  return {
    get failure() {
      return failure;
    },
    onResult
  };
};

type Errors = { field: string; message: string }[] | undefined;

export const fieldError = (errors: Errors, field: string): string | undefined =>
  errors?.find((error) => error.field === field)?.message;

export const createForm = (
  options: {
    reset?: boolean;
    onSuccess?: () => void;
    messagesId?: string;
    focusMessages?: boolean;
    onResult?: (result: ActionResult) => boolean;
  } = {}
) => {
  let pending = $state(false);

  const enhance: SubmitFunction = ({ submitter, formElement }) => {
    pending = true;
    const submitterLabel = submitter?.getAttribute("aria-label");
    return async ({ result, update }) => {
      if (result.type === "error") {
        pending = false;
        const kept = options.onResult?.({
          type: "failure",
          status: 502,
          data: { errorMsg: NOT_SENT },
          location: ""
        });
        if (!kept) toasts.error(NOT_SENT);
        return;
      }
      const handled = options.onResult?.(result) ?? false;
      if (!handled) await update({ reset: result.type === "success" && options.reset !== false });
      pending = false;
      if (result.type === "success") options.onSuccess?.();
      if (options.focusMessages === false) {
        await tick();
        if (!submitterLabel || document.activeElement !== document.body) return;
        const again = document.querySelector<HTMLButtonElement>(
          `[aria-label="${CSS.escape(submitterLabel)}"]`
        );
        (again?.disabled
          ? again.closest("form")?.querySelector<HTMLElement>("button:not([disabled])")
          : again
        )?.focus();
        return;
      }
      if (result.type === "redirect") return;
      if (result.type === "success" && !(result.data?.errorMsg || result.data?.errors)) return;
      await tick();
      const invalidField = formElement.querySelector<HTMLElement>('[aria-invalid="true"]');
      (invalidField ?? document.getElementById(options.messagesId ?? MESSAGES_ID))?.focus();
    };
  };

  return {
    get pending() {
      return pending;
    },
    enhance
  };
};
